package app.samehadaku.dl.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/** Watches the default network so downloads can wait instead of failing. */
@Singleton
class NetworkMonitor @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    @Volatile
    private var current: Network? = manager?.activeNetwork
    private val state = MutableStateFlow(current != null)

    val isOnline: Boolean get() = state.value

    /** Grows on every lost or switched network, so short drops are noticed too. */
    @Volatile
    var changes: Int = 0
        private set

    init {
        runCatching {
            checkNotNull(manager).registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        if (current != null && current != network) changes++
                        current = network
                        state.value = true
                    }

                    override fun onLost(network: Network) {
                        current = null
                        changes++
                        state.value = false
                    }
                },
            )
        }.onFailure { state.value = true } // never block downloads without a callback
    }

    suspend fun awaitOnline() {
        state.first { it }
    }
}
