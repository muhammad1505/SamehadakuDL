package app.samehadaku.dl.data.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRuleTest {

    @Test
    fun wifiSelaluBoleh() {
        DownloadRule.entries.forEach { assertTrue(it.allows(unmetered = true, hour = 12)) }
    }

    @Test
    fun dataSelulerMengikutiAturan() {
        assertTrue(DownloadRule.ANY.allows(false, 12))
        assertFalse(DownloadRule.WIFI_ONLY.allows(false, 2))
        assertTrue(DownloadRule.NIGHT_00_06.allows(false, 0))
        assertFalse(DownloadRule.NIGHT_00_06.allows(false, 6))
        assertFalse(DownloadRule.NIGHT_01_06.allows(false, 0))
    }

    @Test
    fun namaTidakDikenalKembaliKeBebas() {
        assertEquals(DownloadRule.ANY, DownloadRule.fromName("LAMA"))
    }
}
