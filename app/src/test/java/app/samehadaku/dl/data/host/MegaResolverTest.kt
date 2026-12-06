package app.samehadaku.dl.data.host

import java.util.Base64
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MegaResolverTest {

    @Test
    fun `reads file id and key from a mega link`() {
        val ref = MegaUrlParser.parse("https://mega.nz/file/abcDEF123#K1l2M3n4O5p6Q7r8S9t0U1v2W3x4Y5z6")!!

        assertEquals("abcDEF123", ref.fileId)
        assertEquals("K1l2M3n4O5p6Q7r8S9t0U1v2W3x4Y5z6", ref.key)
    }

    @Test
    fun `reads the old hash link form`() {
        val ref = MegaUrlParser.parse("https://mega.nz/#!abcDEF123!K1l2M3n4O5p6Q7r8S9t0U1v2W3x4Y5z6")!!

        assertEquals("abcDEF123", ref.fileId)
        assertEquals("K1l2M3n4O5p6Q7r8S9t0U1v2W3x4Y5z6", ref.key)
    }

    @Test
    fun `rejects folder links and other hosts`() {
        assertNull(MegaUrlParser.parse("https://mega.nz/folder/abcDEF#F!xyz"))
        assertNull(MegaUrlParser.parse("https://pixeldrain.com/u/abc123"))
    }

    @Test
    fun `derives the aes key and counter from the link key`() {
        val raw = ByteArray(32) { index -> index.toByte() }
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(raw)

        val keys = MegaKey.derive(encoded)!!

        // words[i] ^ words[i + 4] for 0x00010203 ^ 0x10111213 == 0x10101010.
        assertArrayEquals(ByteArray(16) { 0x10 }, keys.key)
        assertArrayEquals(
            byteArrayOf(0x10, 0x11, 0x12, 0x13, 0x14, 0x15, 0x16, 0x17, 0, 0, 0, 0, 0, 0, 0, 0),
            keys.iv,
        )
    }

    @Test
    fun `rejects a short key`() {
        assertNull(MegaKey.derive("AAAA"))
    }
}
