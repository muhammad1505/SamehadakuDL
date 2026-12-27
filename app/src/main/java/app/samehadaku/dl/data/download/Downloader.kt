package app.samehadaku.dl.data.download

import android.content.Context
import android.text.format.Formatter
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.data.host.HostResolverRegistry
import app.samehadaku.dl.data.network.HttpClientFactory
import app.samehadaku.dl.data.parser.HostSelector
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.domain.model.AesCtrKey
import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.DownloadTask
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.HostResolveResult
import app.samehadaku.dl.domain.model.VideoFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.Response
import timber.log.Timber
import app.samehadaku.dl.core.EpisodeNumbers

data class DownloadProgress(
    val bytesDone: Long,
    val totalBytes: Long,
    val speedBytesPerSecond: Long,
    val host: Host,
    val fileName: String,
)

fun interface DownloadProgressListener {
    fun onProgress(progress: DownloadProgress)
}

sealed interface DownloadOutcome {
    data class Done(
        val fileName: String,
        val alreadyExisted: Boolean,
        /** Quality actually downloaded, which may differ from the requested one. */
        val format: VideoFormat,
        val resolution: String,
        /** Server that actually served the file; kept for history and notifications. */
        val host: Host,
        val adjusted: Boolean = false,
    ) : DownloadOutcome

    data class Failed(val reasons: List<String>) : DownloadOutcome

    data class Skipped(val reason: String) : DownloadOutcome
}

@Singleton
class Downloader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clients: HttpClientFactory,
    private val resolvers: HostResolverRegistry,
    private val storageWriter: StorageWriter,
    private val settings: SettingsRepository,
    private val turbo: TurboDownloader,
) {

    @Volatile
    private var legacyMigrationDone = false

    suspend fun download(
        task: DownloadTask,
        links: DownloadLinks,
        listener: DownloadProgressListener,
        selectedCandidates: List<HostSelector.Selection>? = null,
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        // Kuramanime only publishes MKV/MP4, so a stored X265 preference must still
        // download at the same resolution instead of skipping the episode.
        val allowQualityFallback = settings.currentQualityDowngrade() ||
            task.format !in links.formats()
        val candidates = selectedCandidates ?: HostSelector.findCandidates(
            links = links,
            format = task.format,
            resolution = task.resolution,
            preferredHost = task.preferredHost,
        ).filter { candidate -> !candidate.adjusted || allowQualityFallback }
        var choices = candidates.filter { candidate -> !candidate.adjusted || allowQualityFallback }

        // Some sources never publish the configured resolution (Kuramanime often tops
        // out at 720p), so use the closest resolution instead of skipping the episode.
        if (choices.isEmpty() && !HostSelector.resolutionAvailable(links, task.resolution)) {
            HostSelector.findNearestTargets(
                links = links,
                format = task.format,
                resolution = task.resolution,
                preferredHost = task.preferredHost,
            )?.let { nearest ->
                choices = listOf(
                    HostSelector.Selection(
                        format = nearest.format,
                        resolution = nearest.resolution,
                        targets = nearest.targets,
                        adjusted = true,
                    ),
                )
            }
        }

        if (choices.isEmpty()) {
            Timber.i(
                "No %s %s candidate for %s",
                task.format.label,
                task.resolution,
                task.episodeUrl,
            )
            return@withContext DownloadOutcome.Skipped(
                "Kualitas ${task.format.label} ${task.resolution} tidak tersedia",
            )
        }

        val downloadDir = partialDirectory()
        if (!downloadDir.isDirectory) {
            return@withContext DownloadOutcome.Failed(
                listOf("Folder sementara tidak dapat dibuat"),
            )
        }
        val partFile = File(downloadDir, partFileName(task.id))

        val reasons = mutableListOf<String>()

        for (selection in choices) {
            val actualFormat = selection.format
            val actualResolution = selection.resolution
            Timber.i(
                "Try %s %s (%d host%s)%s for episode %s",
                actualFormat.label,
                actualResolution,
                selection.targets.size,
                if (selection.targets.size == 1) "" else "s",
                if (selection.adjusted) " [fallback format]" else "",
                task.episodeUrl,
            )
            for (target in selection.targets) {
                currentCoroutineContext().ensureActive()
                Timber.i("Try %s: %s", target.host.label, target.url)

                val resolved = when (val result = resolvers.resolve(target.host, target.url)) {
                    is HostResolveResult.Success -> result
                    is HostResolveResult.Failure -> {
                        Timber.w("Resolve %s failed: %s", target.host.label, result.reason)
                        reasons += "${target.host.label}: ${result.reason}"
                        continue
                    }
                }
                val directUrl = resolved.directUrl

                val extension = extensionFor(actualFormat, directUrl)
                val fileName = buildFileName(task, extension)

                when (
                    val result = downloadSingle(
                        host = target.host,
                        directUrl = directUrl,
                        headers = resolved.headers,
                        aesCtr = resolved.aesCtr,
                        fileName = fileName,
                        animeSlug = task.animeSlug,
                        listener = listener,
                        partFile = partFile,
                    )
                ) {
                    is SingleOutcome.Success -> {
                        Timber.i(
                            "Downloaded %s %s from %s%s",
                            actualFormat.label,
                            actualResolution,
                            target.host.label,
                            if (selection.adjusted) " (format fallback)" else "",
                        )
                        return@withContext DownloadOutcome.Done(
                            fileName = fileName,
                            alreadyExisted = result.alreadyExisted,
                            format = actualFormat,
                            resolution = actualResolution,
                            host = target.host,
                            adjusted = selection.adjusted,
                        )
                    }
                    is SingleOutcome.HostFailure -> {
                        Timber.w("Host %s failed: %s", target.host.label, result.reason)
                        reasons += "${target.host.label}: ${result.reason}"
                        continue
                    }
                    is SingleOutcome.Resumable -> {
                        Timber.w("Host %s interrupted: %s", target.host.label, result.reason)
                        reasons += "${target.host.label}: ${result.reason}"
                        // Keep the verified `.part` for this host: moving to another
                        // mirror would discard the bytes already downloaded.
                        return@withContext DownloadOutcome.Failed(reasons.distinct())
                    }
                    is SingleOutcome.LocalFailure -> {
                        reasons += "${target.host.label}: ${result.reason}"
                        return@withContext DownloadOutcome.Failed(reasons.toList())
                    }
                }
            }
        }

        DownloadOutcome.Failed(reasons.toList())
    }

    /** Deletes the resumable files of one task, e.g. after an explicit cancel. */
    fun discardPartial(taskId: String) {
        val dir = partialDirectory()
        PartialDownloads.delete(File(dir, partFileName(taskId)))
    }

    /**
     * Removes partial files no queued, paused or failed task can resume. Callers
     * pass every unfinished task, so a paused download keeps its `.part` here in
     * app storage where the system never clears it as cache.
     */
    fun cleanupOrphanPartials(keepTaskIds: Set<String>) {
        val dir = partialDirectory()
        val files = dir.listFiles() ?: return
        val keepNames = keepTaskIds.mapTo(HashSet()) { partFileName(it) }
        for (file in files) {
            if (!file.name.contains(".part")) continue
            val partName = when {
                file.name.endsWith(".part") -> file.name
                ".part." in file.name -> file.name.substringBefore(".part.") + ".part"
                else -> file.name
            }
            if (partName in keepNames) continue
            runCatching { file.delete() }
        }
    }

    /**
     * `.part` files live in app files storage, not the cache directory: Android may
     * delete cache files when storage runs low, which erased the progress of paused
     * downloads. Parts written by older versions in cacheDir are moved here first so
     * updates do not lose them either.
     */
    private fun partialDirectory(): File {
        val dir = File(context.filesDir, PARTIAL_DIR).apply { mkdirs() }
        migrateLegacyPartials(dir)
        return dir
    }

    private fun migrateLegacyPartials(target: File) {
        if (legacyMigrationDone) return
        legacyMigrationDone = true
        val legacy = File(context.cacheDir, PARTIAL_DIR)
        val files = legacy.listFiles() ?: return
        for (file in files) {
            val destination = File(target, file.name)
            if (destination.exists()) {
                runCatching { file.delete() }
                continue
            }
            if (!runCatching { file.renameTo(destination) }.getOrDefault(false)) {
                Timber.w("Gagal memindahkan file sementara lama: %s", file.name)
            }
        }
        if (legacy.listFiles().isNullOrEmpty()) runCatching { legacy.delete() }
    }

    private fun checkFreeSpace(
        partFile: File,
        totalBytes: Long,
        partialBytes: Long,
    ): String? {
        if (totalBytes <= 0L) return null
        val available = partFile.parentFile?.usableSpace ?: Long.MAX_VALUE
        if (DownloadSpacePolicy.hasEnoughSpace(available, totalBytes, partialBytes)) return null
        val required = DownloadSpacePolicy.requiredFreeBytes(totalBytes, partialBytes)
        return "Ruang penyimpanan tidak cukup: butuh sekitar " +
            Formatter.formatShortFileSize(context, required) +
            ", tersisa " + Formatter.formatShortFileSize(context, available)
    }

    private suspend fun downloadSingle(
        host: Host,
        directUrl: String,
        headers: Map<String, String>,
        aesCtr: AesCtrKey?,
        fileName: String,
        animeSlug: String,
        listener: DownloadProgressListener,
        partFile: File,
    ): SingleOutcome {
        val sourceId = PartialDownloads.sourceId(host, directUrl)
        var meta = PartialDownloads.load(partFile)

        if (aesCtr != null) {
            PartialDownloads.delete(partFile)
            meta = null
        } else if (partFile.exists()) {
            if (meta == null || meta.encrypted || meta.sourceId != sourceId ||
                meta.totalBytes <= 0L
            ) {
                // Legacy or unverifiable partial: discard instead of risking holes.
                PartialDownloads.delete(partFile)
                meta = null
            }
        } else if (meta != null) {
            PartialDownloads.delete(partFile)
            meta = null
        }

        val turboEnabled = runCatching { settings.currentTurboDownloads() }.getOrDefault(true)

        if (aesCtr == null && meta != null && meta.turbo) {
            if (!turboEnabled) {
                PartialDownloads.delete(partFile)
                meta = null
            } else {
                val existing = if (partFile.isFile) partFile.length() else 0L
                checkFreeSpace(partFile, meta.totalBytes, existing)?.let { reason ->
                    return SingleOutcome.LocalFailure(reason)
                }
                val resumed = turbo.download(
                    url = directUrl,
                    headers = headers,
                    partFile = partFile,
                    meta = meta,
                    connections = TURBO_CONNECTIONS,
                    host = host,
                    fileName = fileName,
                    listener = listener,
                )
                when (resumed) {
                    TurboResult.Done -> return saveCompleted(partFile, animeSlug, fileName)
                    is TurboResult.Interrupted -> return SingleOutcome.Resumable(
                        "Koneksi ke host gagal: ${resumed.reason}",
                    )
                    TurboResult.Unsupported -> {
                        PartialDownloads.delete(partFile)
                        meta = null
                    }
                }
            }
        } else if (aesCtr == null && meta == null && !partFile.exists() && turboEnabled) {
            val probe = turbo.probe(directUrl, headers)
            if (probe != null && probe.totalBytes >= MIN_TURBO_TOTAL_BYTES) {
                if (storageWriter.existsWithSize(animeSlug, fileName, probe.totalBytes)) {
                    PartialDownloads.delete(partFile)
                    return SingleOutcome.Success(alreadyExisted = true)
                }
                val existing = if (partFile.isFile) partFile.length() else 0L
                checkFreeSpace(partFile, probe.totalBytes, existing)?.let { reason ->
                    return SingleOutcome.LocalFailure(reason)
                }
                val freshMeta = PartialDownloadMeta(
                    sourceId = sourceId,
                    totalBytes = probe.totalBytes,
                    encrypted = false,
                    turbo = true,
                    etag = probe.etag.orEmpty(),
                    lastModified = probe.lastModified.orEmpty(),
                    segments = planSegments(probe.totalBytes, TURBO_CONNECTIONS)
                        .map { PartialSegment(it.start, it.endInclusive, 0L) },
                )
                if (freshMeta.segments.size > 1) {
                    PartialDownloads.save(partFile, freshMeta)
                    Timber.i(
                        "Turbo: %s over %d connections (%.1f MB)",
                        fileName,
                        freshMeta.segments.size,
                        probe.totalBytes / 1024.0 / 1024.0,
                    )
                    when (
                        val result = turbo.download(
                            url = directUrl,
                            headers = headers,
                            partFile = partFile,
                            meta = freshMeta,
                            connections = TURBO_CONNECTIONS,
                            host = host,
                            fileName = fileName,
                            listener = listener,
                        )
                    ) {
                        TurboResult.Done -> return saveCompleted(partFile, animeSlug, fileName)
                        is TurboResult.Interrupted -> return SingleOutcome.Resumable(
                            "Koneksi ke host gagal: ${result.reason}",
                        )
                        TurboResult.Unsupported -> {
                            PartialDownloads.delete(partFile)
                            meta = null
                        }
                    }
                } else {
                    PartialDownloads.delete(partFile)
                }
            }
        }

        var attempt = 0

        while (attempt < MAX_ATTEMPTS) {
            attempt++
            val previousMeta = PartialDownloads.load(partFile)
            val partSize = if (partFile.isFile) partFile.length() else 0L
            val plan = if (aesCtr != null) {
                PartialPlan.Fresh
            } else {
                PartialResume.plan(partSize, previousMeta, sourceId, encrypted = false)
            }
            val currentMeta: PartialDownloadMeta?
            val resumeFrom: Long
            when (plan) {
                is PartialPlan.ReadyToSave -> return saveCompleted(partFile, animeSlug, fileName)
                is PartialPlan.Resume -> {
                    currentMeta = plan.meta
                    resumeFrom = plan.offset
                }
                PartialPlan.Fresh -> {
                    if (partFile.exists() || previousMeta != null) PartialDownloads.delete(partFile)
                    currentMeta = null
                    resumeFrom = 0L
                }
            }
            val request = Request.Builder()
                .url(directUrl)
                .apply {
                    for ((name, value) in headers) header(name, value)
                    if (resumeFrom > 0L) header("Range", "bytes=$resumeFrom-")
                }
                .build()
            val call = clients.downloadClient.newCall(request)
            val watcher = cancelCallOnCancellation(call)

            var responseOutcome: ResponseOutcome? = null
            try {
                responseOutcome = call.execute().use { response ->
                    handleResponse(
                        response = response,
                        partFile = partFile,
                        fileName = fileName,
                        animeSlug = animeSlug,
                        host = host,
                        listener = listener,
                        resumeFrom = resumeFrom,
                        resumeMeta = currentMeta,
                        sourceId = sourceId,
                        aesCtr = aesCtr,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: IOException) {
                currentCoroutineContext().ensureActive()
                Timber.w(
                    error,
                    "Koneksi terputus saat mengunduh %s (percobaan %d)",
                    fileName,
                    attempt,
                )
                if (attempt < MAX_ATTEMPTS) {
                    delay(RETRY_DELAY_MS * attempt)
                    continue
                }
                val reason = "Koneksi ke host gagal: ${error.message ?: "tidak diketahui"}"
                if (aesCtr == null && partFile.isFile && partFile.length() > 0L) {
                    return SingleOutcome.Resumable(reason)
                }
                return SingleOutcome.HostFailure(reason)
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                PartialDownloads.delete(partFile)
                return SingleOutcome.HostFailure(
                    "Gagal mengunduh dari host: ${error.message ?: "kesalahan tidak diketahui"}",
                )
            } finally {
                watcher.cancel()
            }

            when (val outcome = responseOutcome) {
                is ResponseOutcome.Complete -> return outcome.outcome
                ResponseOutcome.Retry -> continue
                null -> continue
            }
        }

        return SingleOutcome.HostFailure("Unduhan gagal setelah beberapa percobaan")
    }

    private suspend fun saveCompleted(
        partFile: File,
        animeSlug: String,
        fileName: String,
    ): SingleOutcome {
        val saved = storageWriter.save(partFile, animeSlug, fileName)
        if (!saved) {
            // Keep the verified part so a retry does not download the episode again.
            return SingleOutcome.LocalFailure("Gagal menyimpan file ke folder tujuan")
        }
        PartialDownloads.delete(partFile)
        return SingleOutcome.Success(alreadyExisted = false)
    }

    private suspend fun handleResponse(
        response: Response,
        partFile: File,
        fileName: String,
        animeSlug: String,
        host: Host,
        listener: DownloadProgressListener,
        resumeFrom: Long,
        resumeMeta: PartialDownloadMeta?,
        sourceId: String,
        aesCtr: AesCtrKey?,
    ): ResponseOutcome {
        if (response.code == 416 && resumeFrom > 0L) {
            val total = response.header("Content-Range")
                ?.substringAfter("*/", "")
                ?.toLongOrNull()
            if (total != null && partFile.length() == total) {
                return ResponseOutcome.Complete(saveCompleted(partFile, animeSlug, fileName))
            }
            PartialDownloads.delete(partFile)
            return ResponseOutcome.Retry
        }

        if (!response.isSuccessful) {
            if (response.code == 404 || response.code == 410 || response.code == 451) {
                PartialDownloads.delete(partFile)
            }
            return ResponseOutcome.Complete(
                SingleOutcome.HostFailure(httpReason(response.code)),
            )
        }

        val contentType = response.header("Content-Type").orEmpty().lowercase()
        if ("text/html" in contentType) {
            PartialDownloads.delete(partFile)
            return ResponseOutcome.Complete(
                SingleOutcome.HostFailure("Host mengirim halaman web, bukan file"),
            )
        }

        val body = response.body
        if (body == null) {
            return ResponseOutcome.Complete(
                SingleOutcome.HostFailure("Respons kosong dari host"),
            )
        }

        val partial = response.code == 206 && aesCtr == null
        val range = if (partial) parseContentRange(response.header("Content-Range")) else null
        if (partial) {
            if (range == null || range.start != resumeFrom) {
                PartialDownloads.delete(partFile)
                return ResponseOutcome.Retry
            }
            val expectedTotal = resumeMeta?.totalBytes
            if (range.totalBytes == null ||
                (expectedTotal != null && range.totalBytes != expectedTotal)
            ) {
                PartialDownloads.delete(partFile)
                return ResponseOutcome.Retry
            }
            if (resumeMeta != null && !resumeMeta.validatorsMatch(
                    response.header("ETag"),
                    response.header("Last-Modified"),
                )
            ) {
                PartialDownloads.delete(partFile)
                return ResponseOutcome.Retry
            }
        }

        val contentLength = body.contentLength()
        var totalBytes = when {
            partial -> range!!.totalBytes!!
            contentLength >= 0L -> contentLength
            else -> 0L
        }
        if (partial) {
            val expectedLength = range!!.endInclusive - range.start + 1L
            if (contentLength >= 0L && contentLength != expectedLength) {
                PartialDownloads.delete(partFile)
                return ResponseOutcome.Retry
            }
        }

        if (totalBytes > 0L && storageWriter.existsWithSize(animeSlug, fileName, totalBytes)) {
            PartialDownloads.delete(partFile)
            return ResponseOutcome.Complete(SingleOutcome.Success(alreadyExisted = true))
        }

        val append = partial && resumeFrom > 0L && resumeMeta != null && aesCtr == null
        val startBytes = if (append) resumeFrom else 0L
        val existingBytes = when {
            append -> resumeFrom
            partFile.isFile -> partFile.length()
            else -> 0L
        }
        checkFreeSpace(partFile, totalBytes, existingBytes)?.let { reason ->
            return ResponseOutcome.Complete(SingleOutcome.LocalFailure(reason))
        }
        if (!append) runCatching { partFile.delete() }

        if (totalBytes > 0L) {
            PartialDownloads.save(
                partFile,
                PartialDownloadMeta(
                    sourceId = sourceId,
                    totalBytes = totalBytes,
                    encrypted = aesCtr != null,
                    turbo = false,
                    etag = response.header("ETag")?.takeIf { it.isNotBlank() }
                        ?: resumeMeta?.etag.orEmpty(),
                    lastModified = response.header("Last-Modified")?.takeIf { it.isNotBlank() }
                        ?: resumeMeta?.lastModified.orEmpty(),
                ),
            )
        } else {
            runCatching { PartialDownloads.metaFile(partFile).delete() }
        }

        listener.onProgress(
            DownloadProgress(
                bytesDone = startBytes,
                totalBytes = totalBytes,
                speedBytesPerSecond = 0L,
                host = host,
                fileName = fileName,
            ),
        )

        val cipher = aesCtr?.let { keys ->
            try {
                Cipher.getInstance("AES/CTR/NoPadding").apply {
                    init(
                        Cipher.DECRYPT_MODE,
                        SecretKeySpec(keys.key, "AES"),
                        IvParameterSpec(keys.iv),
                    )
                }
            } catch (error: Exception) {
                PartialDownloads.delete(partFile)
                return ResponseOutcome.Complete(
                    SingleOutcome.HostFailure("Gagal menyiapkan dekripsi MEGA"),
                )
            }
        }

        FileOutputStream(partFile, append).use { output ->
            body.byteStream().use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                var written = startBytes
                var lastBytes = startBytes
                var lastUpdate = System.currentTimeMillis()

                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    if (cipher == null) {
                        output.write(buffer, 0, read)
                    } else {
                        val decrypted = cipher.update(buffer, 0, read)
                        if (decrypted != null && decrypted.isNotEmpty()) {
                            output.write(decrypted)
                        }
                    }
                    written += read

                    val now = System.currentTimeMillis()
                    if (now - lastUpdate >= PROGRESS_INTERVAL_MS) {
                        val elapsed = (now - lastUpdate).coerceAtLeast(1L)
                        val speed = ((written - lastBytes) * 1000L / elapsed).coerceAtLeast(0L)
                        listener.onProgress(
                            DownloadProgress(written, totalBytes, speed, host, fileName),
                        )
                        lastUpdate = now
                        lastBytes = written
                    }
                }
                if (cipher != null) {
                    val tail = cipher.doFinal()
                    if (tail != null && tail.isNotEmpty()) output.write(tail)
                }
                output.flush()
                runCatching { output.fd.sync() }
            }
        }

        val finalSize = partFile.length()
        if (totalBytes <= 0L) totalBytes = finalSize

        if (totalBytes > 0L && finalSize < totalBytes) {
            return ResponseOutcome.Retry
        }
        if (totalBytes > 0L && finalSize > totalBytes) {
            PartialDownloads.delete(partFile)
            return ResponseOutcome.Complete(
                SingleOutcome.HostFailure("Ukuran file tidak cocok dengan server"),
            )
        }
        if (finalSize == 0L) {
            PartialDownloads.delete(partFile)
            return ResponseOutcome.Complete(
                SingleOutcome.HostFailure("Host mengirim file kosong"),
            )
        }

        listener.onProgress(
            DownloadProgress(finalSize, totalBytes, 0L, host, fileName),
        )

        return ResponseOutcome.Complete(saveCompleted(partFile, animeSlug, fileName))
    }

    /**
     * `<Judul Anime> Episode <n>.<ext>`, e.g. `Shuiro no Kamen Episode 10.mkv`.
     * The anime folder already separates series, so the old
     * `<episode-slug>_<FORMAT>_<resolution>` suffix only made the file manager hard
     * to read. Files from earlier versions keep their old names and stay readable.
     */
    private fun buildFileName(task: DownloadTask, extension: String): String {
        val title = UrlUtils.fileNameSafe(
            Names.fromSlug(task.animeSlug.ifBlank { "anime" }),
        ).trim('.').ifBlank { "Anime" }
        return "$title Episode ${EpisodeNumbers.format(task.episodeNumber)}.$extension"
    }

    private fun extensionFor(format: VideoFormat, directUrl: String): String {
        var extension = if (format.label.contains("mp4", ignoreCase = true)) "mp4" else "mkv"
        val lower = directUrl.lowercase()
        if (".rar" in lower) {
            extension = "rar"
        } else if (".zip" in lower) {
            extension = "zip"
        }
        return extension
    }

    private fun partFileName(taskId: String): String {
        val safe = UrlUtils.fileNameSafe(taskId).ifBlank { "download" }
        return "task-$safe.part"
    }

    private fun httpReason(code: Int): String = when (code) {
        451 -> "diblokir/dihapus oleh host (takedown), bukan masalah aplikasi"
        404, 410 -> "file sudah dihapus dari host"
        429 -> "terkena limit host, coba lagi nanti"
        else -> "HTTP $code"
    }

    private sealed interface ResponseOutcome {
        data class Complete(val outcome: SingleOutcome) : ResponseOutcome
        data object Retry : ResponseOutcome
    }

    private sealed interface SingleOutcome {
        data class Success(val alreadyExisted: Boolean) : SingleOutcome
        data class HostFailure(val reason: String) : SingleOutcome
        /** Network dropped mid-transfer; keep the `.part` instead of switching mirrors. */
        data class Resumable(val reason: String) : SingleOutcome
        data class LocalFailure(val reason: String) : SingleOutcome
    }

    private companion object {
        const val PARTIAL_DIR = "downloads"
        const val MAX_ATTEMPTS = 3
        const val RETRY_DELAY_MS = 500L
        const val BUFFER_SIZE = 64 * 1024
        const val PROGRESS_INTERVAL_MS = 500L
    }
}
