package app.samehadaku.dl.presentation.collections

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoAccessTest {

    @Test
    fun aksesSebagianHanyaAdaDiAndroid14KeAtas() {
        assertEquals(VideoAccess.FULL, videoAccessOf(34, full = true, selected = false))
        assertEquals(VideoAccess.PARTIAL, videoAccessOf(34, full = false, selected = true))
        assertEquals(VideoAccess.NONE, videoAccessOf(33, full = false, selected = true))
        assertEquals(VideoAccess.NONE, videoAccessOf(34, full = false, selected = false))
    }
}
