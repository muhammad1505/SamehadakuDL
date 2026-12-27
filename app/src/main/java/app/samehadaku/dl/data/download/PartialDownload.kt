package app.samehadaku.dl.data.download

import app.samehadaku.dl.domain.model.Host
import java.io.File
import java.net.URI
import java.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import okhttp3.Call

/**
 * One byte range of a partial download and how many bytes of it are already on
 * disk. A turbo `.part` file is preallocated to its final size, so the file length
 * alone cannot tell whether a segment was actually written; this progress is what
 * makes a sparse file safe to resume.
 */
data class PartialSegment(
    val start: Long,
    val endInclusive: Long,
    val written: Long = 0L,
) {
    val length: Long get() = endInclusive - start + 1L
    val complete: Boolean get() = written >= length
    fun normalized(): PartialSegment = copy(written = written.coerceIn(0L, length))
}

/**
 * Sidecar next to a `.part` file. It records which server/file the bytes belong to
 * and the validation headers, so a part is never appended with another mirror or
 * another version of the same file.
 */
data class PartialDownloadMeta(
    val sourceId: String,
    val totalBytes: Long,
    val encrypted: Boolean,
    val turbo: Boolean,
    val etag: String = "",
    val lastModified: String = "",
    val segments: List<PartialSegment> = emptyList(),
) {
    fun validatorsMatch(etag: String?, lastModified: String?): Boolean {
        val newEtag = etag?.trim().orEmpty()
        val newLastModified = lastModified?.trim().orEmpty()
        if (this.etag.isNotBlank() && newEtag.isNotBlank() && this.etag != newEtag) return false
        if (this.lastModified.isNotBlank() && newLastModified.isNotBlank() &&
            this.lastModified != newLastModified
        ) {
            return false
        }
        return true
    }

    fun encode(): String = buildString {
        appendLine("v=1")
        appendLine("source=${encodeValue(sourceId)}")
        appendLine("total=$totalBytes")
        appendLine("encrypted=${if (encrypted) 1 else 0}")
        appendLine("turbo=${if (turbo) 1 else 0}")
        appendLine("etag=${encodeValue(etag)}")
        appendLine("last=${encodeValue(lastModified)}")
        appendLine(
            "segments=" + segments.joinToString(",") { "${it.start}:${it.endInclusive}:${it.written}" },
        )
    }

    companion object {
        fun decode(text: String): PartialDownloadMeta? {
            val values = text.lineSequence()
                .filter { it.contains('=') }
                .associate { line ->
                    val index = line.indexOf('=')
                    line.substring(0, index) to line.substring(index + 1)
                }
            if (values["v"] != "1") return null
            val sourceId = decodeValue(values["source"]) ?: return null
            val totalBytes = values["total"]?.toLongOrNull()?.takeIf { it > 0L } ?: return null
            val rawSegments = values["segments"].orEmpty()
            val segments = if (rawSegments.isBlank()) {
                emptyList()
            } else {
                rawSegments.split(',').map { piece ->
                    val parts = piece.split(':')
                    if (parts.size != 3) return null
                    val start = parts[0].toLongOrNull() ?: return null
                    val end = parts[1].toLongOrNull() ?: return null
                    val written = parts[2].toLongOrNull() ?: return null
                    if (start < 0L || end < start || end >= totalBytes) return null
                    PartialSegment(start, end, written).normalized()
                }
            }
            return PartialDownloadMeta(
                sourceId = sourceId,
                totalBytes = totalBytes,
                encrypted = values["encrypted"] == "1",
                turbo = values["turbo"] == "1",
                etag = decodeValue(values["etag"]).orEmpty(),
                lastModified = decodeValue(values["last"]).orEmpty(),
                segments = segments,
            )
        }

        private fun encodeValue(value: String): String =
            Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.toByteArray(Charsets.UTF_8))

        private fun decodeValue(value: String?): String? {
            if (value == null) return null
            if (value.isEmpty()) return ""
            return runCatching {
                String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
            }.getOrNull()
        }
    }
}

object PartialDownloads {

    fun metaFile(partFile: File): File = File(partFile.parentFile, partFile.name + ".meta")

    fun load(partFile: File): PartialDownloadMeta? {
        val metaFile = metaFile(partFile)
        if (!metaFile.isFile) return null
        return runCatching { PartialDownloadMeta.decode(metaFile.readText()) }.getOrNull()
    }

    fun save(partFile: File, meta: PartialDownloadMeta) {
        val metaFile = metaFile(partFile)
        val parent = metaFile.parentFile ?: return
        parent.mkdirs()
        val temp = File(parent, metaFile.name + ".tmp")
        runCatching {
            temp.writeText(meta.encode())
            if (!temp.renameTo(metaFile)) {
                metaFile.writeText(meta.encode())
                temp.delete()
            }
        }
    }

    fun delete(partFile: File) {
        val metaFile = metaFile(partFile)
        runCatching { partFile.delete() }
        runCatching { metaFile.delete() }
        runCatching { File(metaFile.parentFile, metaFile.name + ".tmp").delete() }
    }

    /**
     * Identity of the remote file across URL signatures. A fresh signed query still
     * points at the same path/host, while a different mirror gets another id.
     */
    fun sourceId(host: Host, url: String): String {
        val path = runCatching { URI(url).rawPath.orEmpty() }.getOrDefault("")
        return "${host.name}|$path"
    }

    fun segmentsCover(segments: List<PartialSegment>, totalBytes: Long): Boolean {
        if (segments.isEmpty() || totalBytes <= 0L) return false
        var expected = 0L
        for (segment in segments) {
            if (segment.start != expected || segment.endInclusive < segment.start) return false
            expected = segment.endInclusive + 1L
        }
        return expected == totalBytes
    }
}

/** What to do with the `.part` left by an earlier attempt. */
sealed interface PartialPlan {
    /** Download from the first byte; any existing part must be discarded. */
    data object Fresh : PartialPlan

    /** Append the missing bytes after [offset] of the verified part. */
    data class Resume(val offset: Long, val meta: PartialDownloadMeta) : PartialPlan

    /** The part already holds every byte; copy it to storage without downloading again. */
    data class ReadyToSave(val meta: PartialDownloadMeta) : PartialPlan
}

/**
 * Decides whether a leftover `.part` can resume a single-connection download.
 * A part is only trusted when the sidecar names the same source and size, it is
 * not encrypted or turbo, and the file length lies inside the expected size.
 */
object PartialResume {
    fun plan(
        partSize: Long,
        meta: PartialDownloadMeta?,
        sourceId: String,
        encrypted: Boolean,
    ): PartialPlan {
        if (encrypted || meta == null) return PartialPlan.Fresh
        if (meta.encrypted || meta.turbo) return PartialPlan.Fresh
        if (meta.totalBytes <= 0L || meta.sourceId != sourceId) return PartialPlan.Fresh
        if (partSize <= 0L || partSize > meta.totalBytes) return PartialPlan.Fresh
        if (partSize == meta.totalBytes) return PartialPlan.ReadyToSave(meta)
        return PartialPlan.Resume(partSize, meta)
    }
}

/**
 * Free-space rule for downloads. The `.part` file takes one full copy of the
 * episode and the final save copies it again into the download folder, so the
 * device needs room for both at the same time.
 */
object DownloadSpacePolicy {
    const val COPY_FACTOR: Long = 2L

    fun requiredFreeBytes(totalBytes: Long, partialBytesOnDisk: Long): Long {
        if (totalBytes <= 0L) return 0L
        val existing = partialBytesOnDisk.coerceIn(0L, totalBytes)
        return totalBytes * COPY_FACTOR - existing
    }

    fun hasEnoughSpace(
        availableBytes: Long,
        totalBytes: Long,
        partialBytesOnDisk: Long,
    ): Boolean = availableBytes >= requiredFreeBytes(totalBytes, partialBytesOnDisk)
}

data class ContentRange(
    val start: Long,
    val endInclusive: Long,
    val totalBytes: Long?,
)

private val CONTENT_RANGE = Regex(
    """^bytes\s+(\d+)-(\d+)/(\d+|\*)$""",
    RegexOption.IGNORE_CASE,
)

/** Parses `bytes 100-199/1000`; null when the header is malformed. */
fun parseContentRange(value: String?): ContentRange? {
    val raw = value?.trim().orEmpty()
    val match = CONTENT_RANGE.matchEntire(raw) ?: return null
    val start = match.groupValues[1].toLongOrNull() ?: return null
    val end = match.groupValues[2].toLongOrNull() ?: return null
    val totalRaw = match.groupValues[3]
    val total = if (totalRaw == "*") {
        null
    } else {
        totalRaw.toLongOrNull() ?: return null
    }
    if (start < 0L || end < start) return null
    if (total != null && end >= total) return null
    return ContentRange(start, end, total)
}

/**
 * Calls [Call.cancel] as soon as the coroutine is cancelled instead of waiting for
 * the blocking read to return on its own (which could take the 60s read timeout).
 */
internal suspend fun cancelCallOnCancellation(call: Call): Job {
    val context = currentCoroutineContext()
    return CoroutineScope(context).launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            call.cancel()
        }
    }
}
