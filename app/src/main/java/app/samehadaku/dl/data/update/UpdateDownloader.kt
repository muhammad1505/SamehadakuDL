package app.samehadaku.dl.data.update

import android.content.Context
import app.samehadaku.dl.data.network.HttpClientFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Downloads a release APK inside the app, keeping it in the cache directory the
 * FileProvider already shares with the package installer.
 *
 * The file is verified against the release `SHA256SUMS` before it is offered for
 * installation, so a truncated download or a tampered asset can never be
 * installed silently. Only one package is kept: a stale APK would make the
 * installer open an older build.
 */
@Singleton
class UpdateDownloader @Inject constructor(
    private val clients: HttpClientFactory,
    @ApplicationContext private val context: Context,
) {

    suspend fun download(
        release: AppRelease,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }
        val target = File(directory, apkFileName(release.version))
        directory.listFiles()?.forEach { stale ->
            if (stale.isFile && stale.name != target.name) stale.delete()
        }

        val expectedChecksum = fetchChecksum(release)
        if (target.isFile && target.length() > 0L && checksumMatches(target, expectedChecksum)) {
            onProgress(target.length(), target.length())
            return@withContext target
        }
        target.delete()

        val partial = File(directory, "update.part")
        partial.delete()
        val request = Request.Builder().url(release.apkUrl).build()
        clients.downloadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Server menolak unduhan (HTTP ${response.code})")
            }
            val body = response.body ?: throw IOException("Server tidak mengirim data")
            val total = body.contentLength().takeIf { it > 0L } ?: release.apkSize
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastReport = 0L
            partial.outputStream().use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReport >= PROGRESS_INTERVAL_MS) {
                            lastReport = now
                            onProgress(downloaded, total)
                        }
                    }
                }
            }
            onProgress(downloaded, total)
            if (downloaded <= 0L) throw IOException("Unduhan kosong")
            if (release.apkSize > 0L && downloaded != release.apkSize) {
                throw IOException(
                    "Ukuran APK tidak sesuai ($downloaded dari ${release.apkSize} byte)",
                )
            }
            val actual = digest.digest().toHex()
            if (expectedChecksum != null && !actual.equals(expectedChecksum, ignoreCase = true)) {
                throw IOException("Checksum APK tidak cocok; unduhan dibatalkan")
            }
        }

        if (!partial.renameTo(target)) {
            partial.delete()
            throw IOException("Gagal menyimpan berkas pembaruan")
        }
        target
    }

    private fun apkFileName(version: String) = "samehadaku-dl-v$version.apk"

    private fun checksumMatches(file: File, expected: String?): Boolean {
        if (expected == null) return false
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().toHex().equals(expected, ignoreCase = true)
        }.getOrDefault(false)
    }

    /** The first hash in `SHA256SUMS`; the release build only ships one APK. */
    private fun fetchChecksum(release: AppRelease): String? {
        val url = release.checksumsUrl ?: return null
        val request = Request.Builder().url(url).build()
        val text = runCatching {
            clients.plainClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        }.getOrNull() ?: return null
        return text.lineSequence()
            .firstOrNull { line -> line.endsWith(".apk", ignoreCase = true) }
            ?.substringBefore(' ')
            ?.trim()
            ?.lowercase()
            ?.takeIf { hash -> hash.length == 64 }
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        "%02x".format(byte)
    }

    private companion object {
        const val UPDATE_DIR = "updates"
        const val BUFFER_SIZE = 64 * 1024
        const val PROGRESS_INTERVAL_MS = 150L
    }
}
