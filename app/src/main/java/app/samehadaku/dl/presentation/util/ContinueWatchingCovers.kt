package app.samehadaku.dl.presentation.util

import android.graphics.Bitmap
import app.samehadaku.dl.core.KuramanimeUrls
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SiteMirrors
import app.samehadaku.dl.data.playback.PlaybackProgress
import app.samehadaku.dl.data.repository.AnimeCoverRepository

/**
 * Cover for one watch-history row. Kuramanime streams read the episode page,
 * Samehadaku streams and downloads use the anime slug.
 */
suspend fun AnimeCoverRepository.loadContinueCover(progress: PlaybackProgress): Bitmap? {
    if (progress.isStream) {
        return if (KuramanimeUrls.isKuramanimeUrl(progress.episodeUrl)) {
            loadPageCover(progress.episodeUrl)
        } else {
            // The episode URL knows the anime page; its title carries the
            // episode number, which no `/anime/` page answers for.
            val slug = SiteMirrors.episodeRef(progress.episodeUrl)?.animeSlug
                ?: Names.toSlug(progress.title)
            load(slug)
        }
    }
    return load(Names.toSlug(progress.folderName))
}
