package app.samehadaku.dl.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostTest {

    @Test
    fun `supported mirrors are detected`() {
        assertEquals(Host.KTURBO, Host.fromLink("https://v1.kuramadrive.com/kturbo/abc"))
        assertEquals(Host.KDRIVE, Host.fromLink("https://v1.kuramadrive.com/kdrive/abc"))
        assertEquals(Host.MEGA, Host.fromLink("https://mega.nz/file/abc#key"))
        assertEquals(Host.DROPBOX, Host.fromLink("https://www.dropbox.com/scl/fi/abc/ep.mkv"))
        assertEquals(
            Host.GDRIVE,
            Host.fromLink("https://drive.google.com/file/d/id123/view"),
        )
        assertEquals(Host.PIXELDRAIN, Host.fromLink("https://pixeldrain.com/u/abc"))
        assertEquals(Host.MEDIAFIRE, Host.fromLink("https://www.mediafire.com/file/abc/ep"))
        assertEquals(Host.KRAKENFILES, Host.fromLink("https://krakenfiles.com/view/abc"))
    }

    @Test
    fun `listed but unsupported mirrors are still detected`() {
        assertEquals(Host.TRANSFER, Host.fromLink("https://transfer.it/t/abc"))
        assertEquals(Host.PIKPAK, Host.fromLink("https://pikpak.me/share/abc"))
    }

    @Test
    fun `unsupported mirrors are never a download preference`() {
        assertFalse(Host.TRANSFER.isDownloadable)
        assertFalse(Host.PIKPAK.isDownloadable)
        Host.entries
            .filterNot { it == Host.TRANSFER || it == Host.PIKPAK }
            .forEach { host ->
                assertTrue("${host.label} should be downloadable", host.isDownloadable)
            }
    }

    @Test
    fun `unknown links have no host`() {
        assertNull(Host.fromLink("https://example.com/file/ep.mkv"))
    }
}
