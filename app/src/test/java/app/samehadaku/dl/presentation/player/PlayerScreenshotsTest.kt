package app.samehadaku.dl.presentation.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerScreenshotsTest {

    @Test
    fun `nama file membersihkan karakter yang tidak aman`() {
        val name = PlayerScreenshots.fileName("Judul: Episode 1/2?", 0L)

        assertTrue(name.startsWith("Samehadaku_Judul_Episode_1_2_"))
        assertTrue(name.endsWith(".png"))
        listOf('/', '\\', ':', '?', '*', '"', '<', '>', '|').forEach { character ->
            assertFalse(name.contains(character))
        }
    }

    @Test
    fun `judul kosong tetap menghasilkan nama file`() {
        val name = PlayerScreenshots.fileName("///", 0L)

        assertTrue(name.startsWith("Samehadaku_episode_"))
        assertTrue(name.endsWith(".png"))
    }
}
