package app.samehadaku.dl.presentation.search

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.domain.model.Episode
import app.samehadaku.dl.domain.model.SourceSite
import app.samehadaku.dl.presentation.components.GlassButton
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.InfoBanner
import app.samehadaku.dl.presentation.components.PullRefresh
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.components.StatusPill
import app.samehadaku.dl.presentation.components.GradientButton
import app.samehadaku.dl.presentation.components.GlassTextField
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Danger
import app.samehadaku.dl.presentation.theme.SlateSurface
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.theme.Warning
import app.samehadaku.dl.core.EpisodeNumbers

@Composable
fun SearchDetailScreen(
    onBack: () -> Unit,
    onOpenEpisodes: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenCloudflare: () -> Unit,
    onOpenStream: (String) -> Unit,
    verified: Boolean = false,
    onVerifiedHandled: () -> Unit = {},
    viewModel: SearchDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSubscribeDialog by rememberSaveable { mutableStateOf(false) }
    var lastEpisode by rememberSaveable { mutableStateOf("0") }
    val scrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                SearchDetailEvent.OpenEpisodes -> onOpenEpisodes()
                SearchDetailEvent.OpenQuality -> onOpenQuality()
            }
        }
    }

    LaunchedEffect(verified) {
        if (verified) {
            onVerifiedHandled()
            viewModel.load()
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissMessage()
    }

    if (showSubscribeDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.busy) showSubscribeDialog = false },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Tambah ke Langganan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Masukkan episode terakhir yang sudah kamu tonton atau unduh. " +
                            "Gunakan 0 jika ingin mulai dari episode pertama.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    GlassTextField(
                        value = lastEpisode,
                        onValueChange = { lastEpisode = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                        placeholder = "Episode terakhir (0 jika belum ada)",
                        leadingIcon = Icons.Rounded.Tag,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                    )
                    state.error?.let { error ->
                        Text(error, color = Danger, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSubscribeDialog = false
                        viewModel.subscribe(lastEpisode)
                    },
                    enabled = !state.busy,
                ) {
                    if (state.busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = BrandPrimary,
                        )
                    } else {
                        Text("Simpan langganan", color = BrandPrimary)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubscribeDialog = false }, enabled = !state.busy) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
    }

    ScreenScaffold(
        topBar = {
            ScreenTopBar(
                title = "Detail Anime",
                subtitle = listOfNotNull(
                    SourceSite.fromUrl(state.result?.url).label,
                    state.result?.title,
                ).joinToString(" • "),
                onBack = onBack,
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang detail",
                        onClick = viewModel::load,
                        tint = TextSecondary,
                    )
                },
            )
        },
        snackbarHostState = snackbarHostState,
    ) { padding ->
        PullRefresh(
            refreshing = state.inspecting,
            onRefresh = viewModel::load,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // ScreenScaffold leaves system bar insets to the content, so the scroll body
            // adds the bottom inset itself; otherwise the last control sits under the
            // phone's navigation bar. Remote paging is scroll-driven, so reaching the end
            // of the episode list pulls the next chunk without an extra tap.
            val reachingEnd by remember(scrollState) {
                derivedStateOf {
                    scrollState.maxValue > 0 &&
                        scrollState.value >= scrollState.maxValue - EPISODE_SCROLL_THRESHOLD
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val result = state.result
                if (result == null) {
                    InfoBanner(
                        title = "Hasil pencarian tidak tersedia",
                        message = "Kembali ke pencarian lalu buka hasilnya lagi.",
                        icon = Icons.Rounded.ErrorOutline,
                        accent = Warning,
                    )
                    return@Column
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(16.dp),
                    glow = true,
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        DetailCover(cover = state.cover, title = result.title)
                        Spacer(Modifier.width(13.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                result.title,
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            val meta = listOfNotNull(result.type, result.episodeLabel)
                                .filter { it.isNotBlank() }
                            Text(
                                meta.joinToString(" • ").ifBlank { result.slug },
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(8.dp))
                            StatusPill(
                                text = state.episodeCount?.let {
                                    if (state.hasMoreEpisodes) "$it episode termuat" else "$it episode"
                                } ?: if (state.inspecting) "Membaca episode…" else "Siap diproses",
                                color = if (state.episodeCount != null) BrandMint else BrandPrimary,
                            )
                        }
                    }
                    Spacer(Modifier.height(13.dp))
                    Text(
                        "${result.url}",
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                state.detail?.let { detail ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        detail.rating?.let { rating ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "Rating",
                                    tint = app.samehadaku.dl.presentation.theme.BrandGold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Rating $rating / 10",
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        detail.description?.let { description ->
                            if (detail.rating != null) Spacer(Modifier.height(9.dp))
                            Text(
                                text = description,
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (detail.genres.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = detail.genres.joinToString(" • "),
                                color = BrandMint,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val metadata = listOfNotNull(
                            detail.status?.let { "Status: $it" },
                            detail.type?.let { "Tipe: $it" },
                            detail.source?.let { "Sumber: $it" },
                            detail.duration?.let { "Durasi: $it" },
                            detail.totalEpisodes?.let { "Episode: $it" },
                            detail.season?.let { "Musim: $it" },
                            detail.studio?.let { "Studio: $it" },
                            detail.producers?.let { "Produser: $it" },
                            detail.released?.let { "Rilis: $it" },
                        )
                        if (metadata.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                metadata.chunked(2).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        row.forEach { value ->
                                            Text(
                                                text = value,
                                                color = TextMuted,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Download and follow apply to the whole anime, so they belong above the
                // episode list instead of after a long run of episode rows.
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientButton(
                        text = "Unduh",
                        onClick = viewModel::download,
                        enabled = !state.busy,
                        loading = state.busyAction == "download",
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                    )
                    GlassButton(
                        text = "Langganan",
                        onClick = { showSubscribeDialog = true },
                        enabled = !state.busy,
                        icon = Icons.Rounded.Bookmark,
                        modifier = Modifier.weight(1f),
                        height = 48.dp,
                        tint = BrandMint,
                    )
                }

                Text(
                    "Format, resolusi, dan host unduhan mengikuti Pengaturan. Kamu tidak perlu " +
                        "memilih ulang di setiap menu.",
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                )

                if (state.episodes.isNotEmpty()) {
                    // Episodes are already read while the detail loads, so watching the
                    // newest one never needs the download screen first. The list grows by
                    // itself when the reader scrolls to its end, so a long anime stays
                    // light while older episodes remain reachable.
                    var visibleCount by rememberSaveable(state.result?.url) {
                        mutableStateOf(EPISODE_LIST_LIMIT)
                    }
                    val shown = state.episodes.takeLast(visibleCount).asReversed()
                    LaunchedEffect(
                        reachingEnd,
                        visibleCount,
                        state.episodes.size,
                        state.hasMoreEpisodes,
                        state.loadingMore,
                    ) {
                        if (!reachingEnd || state.loadingMore) return@LaunchedEffect
                        if (visibleCount < state.episodes.size) {
                            visibleCount = (visibleCount + EPISODE_LIST_LIMIT)
                                .coerceAtMost(state.episodes.size)
                        } else if (state.hasMoreEpisodes) {
                            // Older episodes are read from the site only when the reader
                            // actually scrolls down to them.
                            visibleCount += EPISODE_LIST_LIMIT
                            viewModel.loadMoreEpisodes()
                        }
                    }
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Episode",
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${state.episodes.size}${if (state.hasMoreEpisodes) "+" else ""} episode",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            shown.forEach { episode ->
                                EpisodeStreamRow(
                                    episode = episode,
                                    onPlay = { onOpenStream(episode.url) },
                                )
                            }
                            if (state.loadingMore) {
                                Text(
                                    text = "Membaca episode sebelumnya…",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }

                state.needsVerification.let { needs ->
                    if (needs) {
                        InfoBanner(
                            title = "Verifikasi Cloudflare diperlukan",
                            message = "Selesaikan verifikasi lalu kembali ke detail ini.",
                            icon = Icons.Rounded.CloudOff,
                            accent = Warning,
                            actionLabel = "Buka verifikasi",
                            onAction = onOpenCloudflare,
                        )
                    }
                }

                state.error?.let { error ->
                    InfoBanner(
                        title = "Detail belum lengkap",
                        message = error,
                        icon = Icons.Rounded.ErrorOutline,
                        accent = Warning,
                        actionLabel = "Coba lagi",
                        onAction = viewModel::load,
                    )
                }
            }
        }
    }
}

/**
 * Only a handful of episodes are rendered at once and only that many are read when the
 * detail screen opens, so a long anime does not wait for its whole history. The same
 * number is added again each time the reader scrolls to the end of the list.
 */
private const val EPISODE_LIST_LIMIT = 10

/** Distance from the end of the scroll body that triggers loading older episodes. */
private const val EPISODE_SCROLL_THRESHOLD = 320

/** One tappable episode row; tapping it streams the episode right away. */
@Composable
private fun EpisodeStreamRow(episode: Episode, onPlay: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = EpisodeNumbers.format(episode.number),
                color = BrandMint,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Episode ${EpisodeNumbers.format(episode.number)}",
                color = TextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Tonton langsung",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Putar episode ${EpisodeNumbers.format(episode.number)}",
            tint = BrandPrimary,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun DetailCover(cover: Bitmap?, title: String) {
    Box(
        modifier = Modifier
            .size(width = 92.dp, height = 126.dp)
            .clip(RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            Image(
                bitmap = cover.asImageBitmap(),
                contentDescription = "Cover $title",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = BrandPrimary,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}
