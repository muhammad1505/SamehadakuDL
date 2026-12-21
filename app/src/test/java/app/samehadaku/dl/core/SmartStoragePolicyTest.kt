package app.samehadaku.dl.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartStoragePolicyTest {

    @Test
    fun `grace minutes are normalized to an offered option`() {
        assertEquals(60, SmartStoragePolicy.normalizeGraceMinutes(0))
        assertEquals(60, SmartStoragePolicy.normalizeGraceMinutes(60))
        assertEquals(360, SmartStoragePolicy.normalizeGraceMinutes(360))
        assertEquals(4320, SmartStoragePolicy.normalizeGraceMinutes(4320))
        assertEquals(10080, SmartStoragePolicy.normalizeGraceMinutes(10080))
        assertEquals(20160, SmartStoragePolicy.normalizeGraceMinutes(20160))
        assertEquals(1440, SmartStoragePolicy.normalizeGraceMinutes(2000))
    }

    @Test
    fun `grace labels read as hours and days`() {
        assertEquals("1 jam", SmartStoragePolicy.graceLabel(60))
        assertEquals("12 jam", SmartStoragePolicy.graceLabel(720))
        assertEquals("1 hari", SmartStoragePolicy.graceLabel(1440))
        assertEquals("3 hari", SmartStoragePolicy.graceLabel(4320))
        assertEquals("14 hari", SmartStoragePolicy.graceLabel(20160))
    }

    @Test
    fun `a watched file becomes due exactly after the grace period`() {
        val day = 24L * 60L * 60L * 1000L
        val watchedAt = 1_000_000L

        assertFalse(SmartStoragePolicy.isDue(watchedAt, watchedAt, 4320))
        assertFalse(SmartStoragePolicy.isDue(watchedAt, watchedAt + 3 * day - 1, 4320))
        assertTrue(SmartStoragePolicy.isDue(watchedAt, watchedAt + 3 * day, 4320))
        assertTrue(SmartStoragePolicy.isDue(watchedAt, watchedAt + 4 * day, 4320))
    }

    @Test
    fun `a one hour grace period is due after sixty minutes`() {
        val hour = 60L * 60L * 1000L
        val watchedAt = 1_000_000L

        assertFalse(SmartStoragePolicy.isDue(watchedAt, watchedAt + hour - 1, 60))
        assertTrue(SmartStoragePolicy.isDue(watchedAt, watchedAt + hour, 60))
    }

    @Test
    fun `storage limit is normalized to an offered option`() {
        assertEquals(0, SmartStoragePolicy.normalizeStorageLimitGb(0))
        assertEquals(0, SmartStoragePolicy.normalizeStorageLimitGb(-3))
        assertEquals(5, SmartStoragePolicy.normalizeStorageLimitGb(4))
        assertEquals(10, SmartStoragePolicy.normalizeStorageLimitGb(10))
        assertEquals(20, SmartStoragePolicy.normalizeStorageLimitGb(18))
    }

    @Test
    fun `excess bytes only exist above the enabled limit`() {
        val gigabyte = 1024L * 1024L * 1024L

        assertEquals(0L, SmartStoragePolicy.excessBytes(30 * gigabyte, 0))
        assertEquals(0L, SmartStoragePolicy.excessBytes(4 * gigabyte, 5))
        assertEquals(2 * gigabyte, SmartStoragePolicy.excessBytes(7 * gigabyte, 5))
        assertEquals(0L, SmartStoragePolicy.excessBytes(-1L, 5))
    }

    @Test
    fun `due date is the watched time plus the normalized grace period`() {
        val day = 24L * 60L * 60L * 1000L
        val watchedAt = 1_000_000L

        assertEquals(watchedAt + 3 * day, SmartStoragePolicy.dueAt(watchedAt, 4320))
        assertEquals(watchedAt + 7 * day, SmartStoragePolicy.dueAt(watchedAt, 9000))
        assertEquals(0L, SmartStoragePolicy.dueAt(0L, 4320))
    }

    @Test
    fun `future or missing markers are never due`() {
        assertFalse(SmartStoragePolicy.isDue(0L, System.currentTimeMillis(), 4320))
        assertFalse(SmartStoragePolicy.isDue(2_000L, 1_000L, 4320))
    }

    @Test
    fun `manual cleanup bypasses grace only for valid markers`() {
        val day = 24L * 60L * 60L * 1000L
        val watchedAt = 1_000_000L

        assertFalse(
            SmartStoragePolicy.shouldDelete(
                watchedAt,
                watchedAt + day,
                4320,
                ignoreGrace = false,
            ),
        )
        assertTrue(
            SmartStoragePolicy.shouldDelete(
                watchedAt,
                watchedAt + day,
                4320,
                ignoreGrace = true,
            ),
        )
        assertFalse(
            SmartStoragePolicy.shouldDelete(
                0L,
                System.currentTimeMillis(),
                4320,
                ignoreGrace = true,
            ),
        )
        assertFalse(
            SmartStoragePolicy.shouldDelete(
                watchedAt,
                watchedAt - 1,
                4320,
                ignoreGrace = true,
            ),
        )
    }

    @Test
    fun `accumulated watching counts as watched from eighty percent`() {
        val duration = 24L * 60L * 1000L

        assertFalse(SmartStoragePolicy.countsAsWatched(19 * 60_000L, duration))
        assertTrue(SmartStoragePolicy.countsAsWatched(20 * 60_000L, duration))
        assertTrue(SmartStoragePolicy.countsAsWatched(duration, duration))
    }

    @Test
    fun `watching from two sittings adds up`() {
        val duration = 24L * 60L * 1000L
        val firstSitting = 10 * 60_000L
        val secondSitting = 10 * 60_000L

        assertFalse(SmartStoragePolicy.countsAsWatched(firstSitting, duration))
        assertTrue(
            SmartStoragePolicy.countsAsWatched(firstSitting + secondSitting, duration),
        )
    }

    @Test
    fun `unknown duration or empty watching is not watched`() {
        assertFalse(SmartStoragePolicy.countsAsWatched(10L, 0L))
        assertFalse(SmartStoragePolicy.countsAsWatched(0L, 100L))
        assertFalse(SmartStoragePolicy.countsAsWatched(-1L, 100L))
    }

    @Test
    fun `internal player marks watched only at ninety percent`() {
        val duration = 24L * 60L * 1000L

        assertFalse(SmartStoragePolicy.countsAsInternalWatched(0L, duration))
        assertFalse(SmartStoragePolicy.countsAsInternalWatched(duration / 2, duration))
        assertFalse(SmartStoragePolicy.countsAsInternalWatched(duration * 89 / 100, duration))
        assertTrue(SmartStoragePolicy.countsAsInternalWatched(duration * 90 / 100, duration))
        assertTrue(SmartStoragePolicy.countsAsInternalWatched(duration, duration))
        assertFalse(SmartStoragePolicy.countsAsInternalWatched(duration, 0L))
    }

    @Test
    fun `resume position near or past the end is rejected`() {
        val duration = 1_440_000L

        assertEquals(0L, SmartStoragePolicy.resumablePositionMs(0L, duration))
        assertEquals(360_000L, SmartStoragePolicy.resumablePositionMs(360_000L, duration))
        assertEquals(
            duration * 89 / 100,
            SmartStoragePolicy.resumablePositionMs(duration * 89 / 100, duration),
        )
        assertEquals(0L, SmartStoragePolicy.resumablePositionMs(duration * 90 / 100, duration))
        assertEquals(0L, SmartStoragePolicy.resumablePositionMs(duration, duration))
        assertEquals(0L, SmartStoragePolicy.resumablePositionMs(duration + 1, duration))
        assertEquals(0L, SmartStoragePolicy.resumablePositionMs(-5L, duration))
        // Without a known duration the raw position is kept until the player can verify it.
        assertEquals(360_000L, SmartStoragePolicy.resumablePositionMs(360_000L, 0L))
    }

    @Test
    fun `a single sitting longer than three times the duration is discarded`() {
        val duration = 24L * 60L * 1000L

        assertEquals(0L, SmartStoragePolicy.usableSessionMs(73 * 60_000L, duration))
        assertEquals(72 * 60_000L, SmartStoragePolicy.usableSessionMs(72 * 60_000L, duration))
        assertEquals(20 * 60_000L, SmartStoragePolicy.usableSessionMs(20 * 60_000L, duration))
        assertEquals(0L, SmartStoragePolicy.usableSessionMs(20 * 60_000L, 0L))
        assertEquals(0L, SmartStoragePolicy.usableSessionMs(-5L, duration))
    }

    @Test
    fun `deletion requires a recorded positive size`() {
        assertFalse(SmartStoragePolicy.hasUsableSize(0L))
        assertFalse(SmartStoragePolicy.hasUsableSize(-1L))
        assertTrue(SmartStoragePolicy.hasUsableSize(1L))
    }

    @Test
    fun `folder keys are stable and sanitized`() {
        assertEquals(
            SmartStoragePolicy.key("one-piece", "01.mkv"),
            SmartStoragePolicy.key("one-piece", "01.mkv"),
        )
        assertEquals(
            SmartStoragePolicy.key("one:piece", "01.mkv"),
            SmartStoragePolicy.key("one_piece", "01.mkv"),
        )
    }

    @Test
    fun `generated download names are recognized for legacy adoption`() {
        assertTrue(
            SmartStoragePolicy.looksLikeAppDownloadName(
                "one-piece-episode-1096_MKV_1080p.mkv",
            ),
        )
        assertTrue(SmartStoragePolicy.looksLikeAppDownloadName("episode_MP4_720p.MP4"))
        assertTrue(SmartStoragePolicy.looksLikeAppDownloadName("movie_X265_HD.mkv"))
        assertTrue(SmartStoragePolicy.looksLikeAppDownloadName("special_MKV_480p.webm"))
    }

    @Test
    fun `episode titled download names are recognized too`() {
        assertTrue(
            SmartStoragePolicy.looksLikeAppDownloadName("Shuiro no Kamen Episode 10.mkv"),
        )
        assertTrue(SmartStoragePolicy.looksLikeAppDownloadName("One Piece Episode 1096.MP4"))
        assertFalse(SmartStoragePolicy.looksLikeAppDownloadName("Episode 10.mkv"))
        assertFalse(SmartStoragePolicy.looksLikeAppDownloadName("Episode 10.part"))
    }

    @Test
    fun `arbitrary user videos are not treated as app downloads`() {
        assertFalse(SmartStoragePolicy.looksLikeAppDownloadName("video liburan.mp4"))
        assertFalse(SmartStoragePolicy.looksLikeAppDownloadName("episode_AVI_720p.avi"))
        assertFalse(SmartStoragePolicy.looksLikeAppDownloadName("episode_MKV_4k.mkv"))
        assertFalse(SmartStoragePolicy.looksLikeAppDownloadName("episode_MKV_1080p.part"))
        assertFalse(SmartStoragePolicy.looksLikeAppDownloadName("episode_MKV_1080p.rar"))
    }
}
