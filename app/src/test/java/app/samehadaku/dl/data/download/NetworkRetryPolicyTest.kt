package app.samehadaku.dl.data.download

import app.samehadaku.dl.domain.model.DownloadState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkRetryPolicyTest {

    private fun retry(
        state: DownloadState = DownloadState.FAILED,
        online: Boolean = true,
        changed: Boolean = false,
        retries: Int = 0,
    ) = DownloadQueuePolicy.shouldRetryForNetwork(state, online, changed, retries)

    @Test
    fun diulangSaatJaringanPutusAtauBerganti() {
        assertTrue(retry(online = false))
        assertTrue(retry(changed = true))
        assertTrue(retry(state = DownloadState.SKIPPED, online = false))
    }

    @Test
    fun tidakDiulangUntukKegagalanBiasaAtauSudahBatas() {
        assertFalse(retry())
        assertFalse(retry(state = DownloadState.DONE, online = false))
        assertFalse(retry(online = false, retries = DownloadQueuePolicy.MAX_NETWORK_RETRIES))
    }
}
