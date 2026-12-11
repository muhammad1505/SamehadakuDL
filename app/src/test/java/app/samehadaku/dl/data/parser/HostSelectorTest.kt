package app.samehadaku.dl.data.parser

import app.samehadaku.dl.domain.model.DownloadLinks
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.VideoFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostSelectorTest {

    private val links = DownloadLinks(
        linkedMapOf(
            VideoFormat.MKV to linkedMapOf(
                "1080p" to linkedMapOf(
                    Host.PIXELDRAIN to "https://pixeldrain.com/u/p1080",
                    Host.MEDIAFIRE to "https://www.mediafire.com/file/m1080",
                ),
            ),
            VideoFormat.MP4 to linkedMapOf(
                "720p" to linkedMapOf(
                    Host.PIXELDRAIN to "https://pixeldrain.com/u/p720",
                ),
            ),
        ),
    )

    @Test
    fun `preferred host is first then fallback hosts`() {
        val ordered = HostSelector.findTargets(links, "mkv", "1080p", "mediafire")
        assertEquals(2, ordered.size)
        assertEquals(Host.MEDIAFIRE, ordered[0].host)
        assertEquals(Host.PIXELDRAIN, ordered[1].host)
    }

    @Test
    fun `preferred pixeldrain puts pixeldrain first`() {
        val ordered = HostSelector.findTargets(links, "MKV", "1080p", "Pixeldrain")
        assertEquals(Host.PIXELDRAIN, ordered[0].host)
        assertEquals(Host.MEDIAFIRE, ordered[1].host)
    }

    @Test
    fun `no matching quality returns empty list`() {
        assertTrue(HostSelector.findTargets(links, "x265", "1080p", "pixeldrain").isEmpty())
        assertTrue(HostSelector.findTargets(links, "mkv", "360p", "pixeldrain").isEmpty())
    }

    @Test
    fun `same resolution on another format is used when the chosen format is missing`() {
        val selection = HostSelector.findBestTargets(
            links,
            VideoFormat.X265,
            "720p",
            Host.PIXELDRAIN,
        )!!
        assertTrue(selection.adjusted)
        assertEquals(VideoFormat.MP4, selection.format)
        assertEquals("720p", selection.resolution)
        assertEquals(Host.PIXELDRAIN, selection.targets.first().host)
    }

    @Test
    fun `format fallback follows the configured format order`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "480p" to linkedMapOf(
                        Host.MEDIAFIRE to "https://www.mediafire.com/file/m480",
                    ),
                ),
                VideoFormat.MP4 to linkedMapOf(
                    "480p" to linkedMapOf(
                        Host.PIXELDRAIN to "https://pixeldrain.com/u/p480",
                    ),
                ),
            ),
        )
        val selection = HostSelector.findBestTargets(
            mixed,
            VideoFormat.X265,
            "480p",
            Host.PIXELDRAIN,
        )!!
        assertTrue(selection.adjusted)
        assertEquals(VideoFormat.MKV, selection.format)
        assertEquals(Host.MEDIAFIRE, selection.targets.first().host)
    }

    @Test
    fun `exact format on a fallback host wins before changing format`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.X265 to linkedMapOf(
                    "480p" to linkedMapOf(
                        Host.GOFILE to "https://gofile.io/d/x265-480",
                    ),
                ),
                VideoFormat.MKV to linkedMapOf(
                    "480p" to linkedMapOf(
                        Host.ACEFILE to "https://acefile.co/f/mkv-480",
                    ),
                ),
            ),
        )
        val selection = HostSelector.findBestTargets(
            mixed,
            VideoFormat.X265,
            "480p",
            Host.ACEFILE,
        )!!
        assertEquals(false, selection.adjusted)
        assertEquals(VideoFormat.X265, selection.format)
        assertEquals(Host.GOFILE, selection.targets.single().host)
    }

    @Test
    fun `resolution never changes during format fallback`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.X265 to linkedMapOf(
                    "720p" to linkedMapOf(
                        Host.ACEFILE to "https://acefile.co/f/x265-720",
                    ),
                ),
                VideoFormat.MKV to linkedMapOf(
                    "480p" to linkedMapOf(
                        Host.GOFILE to "https://gofile.io/d/mkv-480",
                    ),
                ),
            ),
        )
        val selection = HostSelector.findBestTargets(
            mixed,
            VideoFormat.X265,
            "480p",
            Host.ACEFILE,
        )!!
        assertEquals(VideoFormat.MKV, selection.format)
        assertEquals("480p", selection.resolution)
        assertNull(
            HostSelector.findBestTargets(
                mixed,
                VideoFormat.X265,
                "360p",
                Host.ACEFILE,
            ),
        )
    }

    @Test
    fun `exact quality is not reported as adjusted`() {
        val selection = HostSelector.findBestTargets(
            links,
            VideoFormat.MKV,
            "1080p",
            Host.MEDIAFIRE,
        )!!
        assertEquals(false, selection.adjusted)
        assertEquals(Host.MEDIAFIRE, selection.targets.first().host)
    }

    @Test
    fun `no links at all returns null`() {
        assertNull(
            HostSelector.findBestTargets(
                DownloadLinks.EMPTY,
                VideoFormat.MKV,
                "480p",
                Host.PIXELDRAIN,
            ),
        )
    }

    @Test
    fun `nearest fallback climbs to a higher resolution before 360p`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "720p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv720"),
                ),
                VideoFormat.MP4 to linkedMapOf(
                    "360p" to linkedMapOf(Host.PIXELDRAIN to "https://pixeldrain.com/u/mp4360"),
                ),
            ),
        )
        val nearest = HostSelector.findNearestTargets(
            mixed,
            VideoFormat.MKV,
            "480p",
            Host.PIXELDRAIN,
        )!!
        assertEquals(VideoFormat.MKV, nearest.format)
        assertEquals("720p", nearest.resolution)
    }

    @Test
    fun `nearest fallback prefers the resolution before the format`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "360p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv360"),
                ),
                VideoFormat.MP4 to linkedMapOf(
                    "720p" to linkedMapOf(Host.PIXELDRAIN to "https://pixeldrain.com/u/mp4720"),
                ),
            ),
        )
        val nearest = HostSelector.findNearestTargets(
            mixed,
            VideoFormat.MKV,
            "480p",
            Host.PIXELDRAIN,
        )!!
        assertEquals(VideoFormat.MP4, nearest.format)
        assertEquals("720p", nearest.resolution)
    }

    @Test
    fun `360p is the last resort when nothing else exists`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "360p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv360"),
                ),
            ),
        )
        val nearest = HostSelector.findNearestTargets(
            mixed,
            VideoFormat.MKV,
            "480p",
            Host.GOFILE,
        )!!
        assertEquals("360p", nearest.resolution)
    }

    @Test
    fun `fallback candidates skip the dead resolution and climb to 720p first`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "360p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv360"),
                    "480p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv480"),
                    "1080p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv1080"),
                ),
                VideoFormat.MP4 to linkedMapOf(
                    "720p" to linkedMapOf(Host.PIXELDRAIN to "https://pixeldrain.com/u/mp4720"),
                ),
            ),
        )
        val fallback = HostSelector.findFallbackCandidates(
            mixed,
            VideoFormat.MKV,
            "480p",
            Host.PIXELDRAIN,
        )
        assertEquals(listOf("720p", "1080p", "360p"), fallback.map { it.resolution }.distinct())
        assertTrue(fallback.none { it.resolution == "480p" })
        assertEquals(VideoFormat.MP4, fallback.first().format)
        assertTrue(fallback.all { it.adjusted })
    }

    @Test
    fun `fallback candidates try every format before dropping to 360p`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "360p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv360"),
                    "720p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv720"),
                ),
                VideoFormat.MP4 to linkedMapOf(
                    "720p" to linkedMapOf(Host.PIXELDRAIN to "https://pixeldrain.com/u/mp4720"),
                ),
                VideoFormat.X265 to linkedMapOf(
                    "720p" to linkedMapOf(Host.MEDIAFIRE to "https://www.mediafire.com/file/x265720"),
                ),
            ),
        )
        val fallback = HostSelector.findFallbackCandidates(
            mixed,
            VideoFormat.MKV,
            "480p",
            Host.PIXELDRAIN,
        )
        assertEquals(listOf("720p", "360p"), fallback.map { it.resolution }.distinct())
        assertEquals(
            listOf(VideoFormat.MKV, VideoFormat.MP4, VideoFormat.X265, VideoFormat.MKV),
            fallback.map { it.format },
        )
    }

    @Test
    fun `fallback resolution order keeps 360p last across mirrors`() {
        assertEquals(
            listOf("720p", "1080p", "360p"),
            HostSelector.fallbackResolutionOrder(
                listOf("360p", "1080p", "720p", "480p"),
                "480p",
            ),
        )
    }

    @Test
    fun `automatic quality starts with x265 480p`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "360p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv360"),
                    "1080p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv1080"),
                ),
                VideoFormat.X265 to linkedMapOf(
                    "480p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/x265-480"),
                ),
                VideoFormat.MP4 to linkedMapOf(
                    "480p" to linkedMapOf(Host.MEDIAFIRE to "https://www.mediafire.com/file/mp4-480"),
                ),
            ),
        )
        val selection = HostSelector.bestAvailable(mixed, Host.PIXELDRAIN)!!
        assertEquals(VideoFormat.X265, selection.format)
        assertEquals("480p", selection.resolution)
        assertEquals(false, selection.adjusted)
    }

    @Test
    fun `automatic quality falls back to mkv then mp4 at 480p`() {
        val mkvOnly = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "360p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv360"),
                    "480p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv-480"),
                ),
                VideoFormat.MP4 to linkedMapOf(
                    "480p" to linkedMapOf(Host.MEDIAFIRE to "https://www.mediafire.com/file/mp4-480"),
                ),
            ),
        )
        val mkv = HostSelector.bestAvailable(mkvOnly, Host.PIXELDRAIN)!!
        assertEquals(VideoFormat.MKV, mkv.format)
        assertEquals("480p", mkv.resolution)

        val mp4Only = DownloadLinks(
            linkedMapOf(
                VideoFormat.MP4 to linkedMapOf(
                    "480p" to linkedMapOf(Host.MEDIAFIRE to "https://www.mediafire.com/file/mp4-480"),
                ),
            ),
        )
        val mp4 = HostSelector.bestAvailable(mp4Only, Host.PIXELDRAIN)!!
        assertEquals(VideoFormat.MP4, mp4.format)
        assertEquals("480p", mp4.resolution)
    }

    @Test
    fun `automatic quality climbs to a higher resolution before 360p`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "360p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv360"),
                    "720p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv720"),
                    "1080p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv1080"),
                ),
            ),
        )
        val selection = HostSelector.bestAvailable(mixed, Host.PIXELDRAIN)!!
        assertEquals("720p", selection.resolution)
    }

    @Test
    fun `automatic quality uses 360p only as the last resort`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "1080p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv1080"),
                    "360p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv360"),
                ),
            ),
        )
        assertEquals("1080p", HostSelector.bestAvailable(mixed, Host.PIXELDRAIN)!!.resolution)

        val only360 = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "360p" to linkedMapOf(Host.GOFILE to "https://gofile.io/d/mkv360"),
                ),
            ),
        )
        assertEquals("360p", HostSelector.bestAvailable(only360, Host.PIXELDRAIN)!!.resolution)
    }

    @Test
    fun `automatic quality skips hosts this app cannot download`() {
        val mixed = DownloadLinks(
            linkedMapOf(
                VideoFormat.MKV to linkedMapOf(
                    "480p" to linkedMapOf(
                        Host.PIKPAK to "https://pikpak.example/480",
                        Host.PIXELDRAIN to "https://pixeldrain.com/u/mkv480",
                    ),
                ),
            ),
        )
        val selection = HostSelector.bestAvailable(mixed, Host.PIKPAK)!!
        assertEquals(Host.PIXELDRAIN, selection.targets.first().host)
    }

    @Test
    fun `nearest fallback prefers closest resolution`() {
        val nearest = HostSelector.findNearestTargets(
            links,
            VideoFormat.MKV,
            "900p",
            Host.MEDIAFIRE,
        )!!
        assertEquals("1080p", nearest.resolution)
        assertEquals(Host.MEDIAFIRE, nearest.targets.first().host)
    }
}
