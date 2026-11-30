package app.samehadaku.dl.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {

    @Test
    fun `tag prefix and suffix are ignored`() {
        assertEquals("2.7.19", AppVersion.normalize("v2.7.19"))
        assertEquals("2.7.19", AppVersion.normalize(" 2.7.19 "))
        assertEquals("2.7.19", AppVersion.normalize("v2.7.19-beta"))
        assertNull(AppVersion.normalize("latest"))
    }

    @Test
    fun `newer patch is detected`() {
        assertTrue(AppVersion.isNewer("2.7.19", "2.7.18"))
        assertFalse(AppVersion.isNewer("2.7.18", "2.7.18"))
        assertFalse(AppVersion.isNewer("2.7.17", "2.7.18"))
    }

    @Test
    fun `segment count differences do not fool the comparison`() {
        assertTrue(AppVersion.isNewer("2.8", "2.7.9"))
        assertFalse(AppVersion.isNewer("2.7", "2.7.0"))
        assertEquals(0, AppVersion.compare("v2.7.0", "2.7"))
    }

    @Test
    fun `unparsable candidate is never treated as an update`() {
        assertFalse(AppVersion.isNewer("nightly", "2.7.18"))
        assertFalse(AppVersion.isNewer("", "2.7.18"))
    }
}
