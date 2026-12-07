package app.samehadaku.dl.data.host

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HostUrlParserTest {

    @Test
    fun `dropbox preview link is switched to download`() {
        assertEquals(
            "https://www.dropbox.com/scl/fi/abc/ep.mkv?rlkey=x&dl=1",
            DropboxUrlParser.toDirectUrl("https://www.dropbox.com/scl/fi/abc/ep.mkv?rlkey=x&dl=0"),
        )
    }

    @Test
    fun `dropbox link without a download flag gets one`() {
        assertEquals(
            "https://www.dropbox.com/s/abc/ep.mkv?dl=1",
            DropboxUrlParser.toDirectUrl("https://www.dropbox.com/s/abc/ep.mkv"),
        )
        assertNull(DropboxUrlParser.toDirectUrl("https://pixeldrain.com/d/abc"))
    }

    @Test
    fun `google drive file id becomes a direct download`() {
        assertEquals(
            "id123",
            GoogleDriveUrlParser.fileId("https://drive.google.com/file/d/id123/view?usp=sharing"),
        )
        assertEquals(
            "id456",
            GoogleDriveUrlParser.fileId("https://drive.google.com/open?id=id456"),
        )
        assertNull(GoogleDriveUrlParser.fileId("https://pixeldrain.com/d/abc"))
    }

    @Test
    fun `pixeldrain folder link uses the filesystem api`() {
        assertEquals(
            "https://pixeldrain.com/api/filesystem/K1Hn74dr?download",
            PixeldrainUrlParser.toDirectUrl("https://pixeldrain.com/d/K1Hn74dr"),
        )
    }
}
