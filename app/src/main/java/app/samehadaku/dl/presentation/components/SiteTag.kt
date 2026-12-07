package app.samehadaku.dl.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.samehadaku.dl.domain.model.SourceSite
import app.samehadaku.dl.presentation.theme.BrandAccent
import app.samehadaku.dl.presentation.theme.BrandPrimary

/**
 * Small label naming the site an anime/episode came from. Samehadaku and Kuramanime
 * results are mixed in search, subscriptions and the download queue, so every row
 * that can hold either one shows where the file comes from.
 */
@Composable
fun SiteTag(site: SourceSite, modifier: Modifier = Modifier) {
    StatusPill(
        text = site.label,
        color = if (site == SourceSite.KURAMANIME) BrandAccent else BrandPrimary,
        modifier = modifier,
    )
}
