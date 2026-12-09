package app.samehadaku.dl.data.stream

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Carries the resolved streaming session from the server picker to the player.
 *
 * The URL and its headers are too long (and too fragile) for navigation arguments, so
 * the picker stores them here and the player reads them by route. Only one session is
 * kept: opening another server replaces it.
 */
@Singleton
class StreamPlaybackStore @Inject constructor() {

    data class Session(
        val episodeUrl: String,
        val mediaUrl: String,
        val headers: Map<String, String>,
        val hostLabel: String,
        val title: String,
    )

    @Volatile
    private var current: Session? = null

    fun open(session: Session) {
        current = session
    }

    fun current(): Session? = current

    fun close() {
        current = null
    }
}
