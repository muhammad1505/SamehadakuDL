package app.samehadaku.dl.data.download

import app.samehadaku.dl.domain.model.Host
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartialDownloadTest {

    @Test
    fun `metadata round trips validators and segment progress`() {
        val original = PartialDownloadMeta(
            sourceId = "PIXELDRAIN|/api/file/abc",
            totalBytes = 1_000_000L,
            encrypted = true,
            turbo = true,
            etag = "\"abc123\"",
            lastModified = "Sun, 27 Dec 2026 10:00:00 GMT",
            segments = listOf(
                PartialSegment(0L, 499_999L, written = 123_456L),
                PartialSegment(500_000L, 999_999L, written = 1_000L),
            ),
        )

        val decoded = PartialDownloadMeta.decode(original.encode())

        assertEquals(original, decoded)
    }

    @Test
    fun `metadata survives empty validators and decodes base64 values`() {
        val original = PartialDownloadMeta(
            sourceId = "KDRIVE|/video/file.mkv",
            totalBytes = 42L,
            encrypted = false,
            turbo = false,
        )
        assertEquals(original, PartialDownloadMeta.decode(original.encode()))
    }

    @Test
    fun `malformed metadata is rejected`() {
        assertNull(PartialDownloadMeta.decode(""))
        assertNull(PartialDownloadMeta.decode("v=2\ntotal=10"))
        assertNull(PartialDownloadMeta.decode("v=1\nsource=c29tZQ\ntotal=0"))
        assertNull(PartialDownloadMeta.decode("v=1\nsource=c29tZQ\ntotal=10\nsegments=0:10:0"))
        assertNull(PartialDownloadMeta.decode("v=1\nsource=c29tZQ\ntotal=10\nsegments=0:4"))
        assertNull(PartialDownloadMeta.decode("v=1\nsource=c29tZQ\ntotal=10\nsegments=a:b:c"))
        assertNull(PartialDownloadMeta.decode("v=1\nsource=!!!\ntotal=10"))
    }

    @Test
    fun `segment written progress is clamped while decoding`() {
        val decoded = PartialDownloadMeta.decode(
            "v=1\nsource=c29tZQ\ntotal=100\nsegments=0:49:999,50:99:-5",
        )!!
        assertEquals(
            listOf(
                PartialSegment(0L, 49L, written = 50L),
                PartialSegment(50L, 99L, written = 0L),
            ),
            decoded.segments,
        )
    }

    @Test
    fun `validators reject a changed server file but accept missing ones`() {
        val meta = PartialDownloadMeta(
            sourceId = "PIXELDRAIN|/f",
            totalBytes = 10L,
            encrypted = false,
            turbo = false,
            etag = "etag-a",
            lastModified = "date-a",
        )

        assertTrue(meta.validatorsMatch("etag-a", "date-a"))
        assertTrue(meta.validatorsMatch(null, null))
        assertTrue(meta.validatorsMatch("etag-a", null))
        assertFalse(meta.validatorsMatch("etag-b", "date-a"))
        assertFalse(meta.validatorsMatch("etag-a", "date-b"))
    }

    @Test
    fun `sidecar is saved next to the part and removed together`() {
        val dir = Files.createTempDirectory("partial-test").toFile()
        try {
            val part = File(dir, "task-1.part")
            part.writeBytes(ByteArray(10))
            val meta = PartialDownloadMeta(
                sourceId = "PIXELDRAIN|/f",
                totalBytes = 10L,
                encrypted = false,
                turbo = false,
            )

            PartialDownloads.save(part, meta)

            val metaFile = PartialDownloads.metaFile(part)
            assertEquals("task-1.part.meta", metaFile.name)
            assertTrue(metaFile.isFile)
            assertEquals(meta, PartialDownloads.load(part))

            PartialDownloads.delete(part)

            assertFalse(part.exists())
            assertFalse(metaFile.exists())
            assertNull(PartialDownloads.load(part))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `source id ignores signed query parameters but separates hosts and paths`() {
        assertEquals(
            "PIXELDRAIN|/api/file/abc",
            PartialDownloads.sourceId(Host.PIXELDRAIN, "https://cdn.test/api/file/abc?token=1"),
        )
        assertEquals(
            "PIXELDRAIN|/api/file/abc",
            PartialDownloads.sourceId(Host.PIXELDRAIN, "https://cdn.test/api/file/abc?token=2"),
        )
        assertFalse(
            PartialDownloads.sourceId(Host.PIXELDRAIN, "https://cdn.test/api/file/abc") ==
                PartialDownloads.sourceId(Host.GOFILE, "https://cdn.test/api/file/abc"),
        )
        assertFalse(
            PartialDownloads.sourceId(Host.PIXELDRAIN, "https://cdn.test/api/file/abc") ==
                PartialDownloads.sourceId(Host.PIXELDRAIN, "https://cdn.test/api/file/def"),
        )
    }

    @Test
    fun `segments only cover a file when contiguous and exact`() {
        val segments = listOf(
            PartialSegment(0L, 49L),
            PartialSegment(50L, 99L),
        )

        assertTrue(PartialDownloads.segmentsCover(segments, 100L))
        assertFalse(PartialDownloads.segmentsCover(segments, 101L))
        assertFalse(PartialDownloads.segmentsCover(emptyList(), 100L))
        assertFalse(PartialDownloads.segmentsCover(segments, 0L))
        assertFalse(
            PartialDownloads.segmentsCover(
                listOf(PartialSegment(0L, 39L), PartialSegment(50L, 99L)),
                100L,
            ),
        )
        assertFalse(
            PartialDownloads.segmentsCover(
                listOf(PartialSegment(0L, 60L), PartialSegment(50L, 99L)),
                100L,
            ),
        )
        assertFalse(
            PartialDownloads.segmentsCover(
                listOf(PartialSegment(0L, 99L), PartialSegment(100L, 109L)),
                100L,
            ),
        )
    }

    @Test
    fun `content range parser reads known and unknown totals`() {
        assertEquals(ContentRange(0L, 99L, 1000L), parseContentRange("bytes 0-99/1000"))
        assertEquals(ContentRange(100L, 199L, null), parseContentRange("bytes 100-199/*"))
        assertEquals(ContentRange(0L, 0L, 1L), parseContentRange("BYTES 0-0/1"))

        assertNull(parseContentRange(null))
        assertNull(parseContentRange(""))
        assertNull(parseContentRange("bytes */1000"))
        assertNull(parseContentRange("bytes 100-199 1000"))
        assertNull(parseContentRange("bytes 100-99/1000"))
        assertNull(parseContentRange("bytes 0-1000/1000"))
        assertNull(parseContentRange("bytes 0-9/abc"))
    }

    @Test
    fun `matching partial resumes from the bytes already on disk`() {
        val meta = PartialDownloadMeta(
            sourceId = "PIXELDRAIN|/api/file/abc",
            totalBytes = 1000L,
            encrypted = false,
            turbo = false,
        )

        val plan = PartialResume.plan(
            partSize = 400L,
            meta = meta,
            sourceId = "PIXELDRAIN|/api/file/abc",
            encrypted = false,
        )

        assertEquals(PartialPlan.Resume(400L, meta), plan)
    }

    @Test
    fun `complete partial is saved without downloading again`() {
        val meta = PartialDownloadMeta(
            sourceId = "PIXELDRAIN|/api/file/abc",
            totalBytes = 1000L,
            encrypted = false,
            turbo = false,
        )

        val plan = PartialResume.plan(1000L, meta, meta.sourceId, encrypted = false)

        assertEquals(PartialPlan.ReadyToSave(meta), plan)
    }

    @Test
    fun `partial from another source, size, or encrypted task starts fresh`() {
        val meta = PartialDownloadMeta(
            sourceId = "PIXELDRAIN|/api/file/abc",
            totalBytes = 1000L,
            encrypted = false,
            turbo = false,
        )
        val source = meta.sourceId

        assertEquals(PartialPlan.Fresh, PartialResume.plan(400L, meta, "GOFILE|/x", false))
        assertEquals(PartialPlan.Fresh, PartialResume.plan(400L, meta, source, true))
        assertEquals(PartialPlan.Fresh, PartialResume.plan(1200L, meta, source, false))
        assertEquals(PartialPlan.Fresh, PartialResume.plan(0L, meta, source, false))
        assertEquals(
            PartialPlan.Fresh,
            PartialResume.plan(400L, meta.copy(turbo = true), source, false),
        )
        assertEquals(
            PartialPlan.Fresh,
            PartialResume.plan(400L, meta.copy(encrypted = true), source, false),
        )
        assertEquals(PartialPlan.Fresh, PartialResume.plan(400L, null, source, false))
    }

    @Test
    fun `free space rule reserves room for the part and the final copy`() {
        assertEquals(2000L, DownloadSpacePolicy.requiredFreeBytes(1000L, 0L))
        assertEquals(1600L, DownloadSpacePolicy.requiredFreeBytes(1000L, 400L))
        // Existing part never lowers the requirement below one full copy.
        assertEquals(1000L, DownloadSpacePolicy.requiredFreeBytes(1000L, 1500L))
        assertEquals(0L, DownloadSpacePolicy.requiredFreeBytes(0L, 0L))

        assertTrue(DownloadSpacePolicy.hasEnoughSpace(2000L, 1000L, 0L))
        assertFalse(DownloadSpacePolicy.hasEnoughSpace(1999L, 1000L, 0L))
        assertTrue(DownloadSpacePolicy.hasEnoughSpace(1000L, 1000L, 1000L))
        assertFalse(DownloadSpacePolicy.hasEnoughSpace(999L, 1000L, 1000L))
        assertTrue(DownloadSpacePolicy.hasEnoughSpace(0L, 0L, 0L))
    }
}
