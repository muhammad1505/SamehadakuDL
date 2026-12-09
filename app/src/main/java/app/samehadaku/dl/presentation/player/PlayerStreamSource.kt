package app.samehadaku.dl.presentation.player

import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource

/**
 * Hosts that check the request origin (Google Drive, MediaFire, Gofile) reject a bare
 * media request, so a streamed episode is prepared with the resolver's headers while
 * downloaded files keep the plain item.
 */
@UnstableApi
internal fun ExoPlayer.setStreamMediaItem(url: String, headers: Map<String, String>) {
    val item = MediaItem.fromUri(url)
    if (headers.isEmpty()) {
        setMediaItem(item)
        return
    }
    val dataSource = DefaultHttpDataSource.Factory()
        .setDefaultRequestProperties(headers)
        .setAllowCrossProtocolRedirects(true)
    setMediaSource(ProgressiveMediaSource.Factory(dataSource).createMediaSource(item))
}
