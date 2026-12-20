package app.samehadaku.dl.presentation.catalog

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.CatalogMode
import app.samehadaku.dl.presentation.components.EmptyState
import app.samehadaku.dl.presentation.components.CompactLayout
import app.samehadaku.dl.presentation.components.GlassButton
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.InfoBanner
import app.samehadaku.dl.presentation.components.PillChip
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.components.SegmentTab
import app.samehadaku.dl.presentation.components.PullRefresh
import app.samehadaku.dl.presentation.components.SegmentedTabs
import app.samehadaku.dl.presentation.components.pressable
import app.samehadaku.dl.presentation.theme.BrandPink
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Ink
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary

@Composable
fun CatalogScreen(
    onBack: () -> Unit,
    onOpenDetail: () -> Unit,
    viewModel: CatalogViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val visibleItems = if (state.source == null) {
        state.items
    } else {
        state.items.filter { it.source == state.source }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                CatalogEvent.OpenDetail -> onOpenDetail()
            }
        }
    }

    ScreenScaffold(
        topBar = {
            ScreenTopBar(
                title = "Daftar Anime",
                subtitle = state.mode.description,
                onBack = onBack,
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Muat ulang katalog",
                        onClick = viewModel::retry,
                        tint = TextSecondary,
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(CompactLayout.itemSpacing),
        ) {
            SegmentedTabs(
                tabs = CatalogMode.entries.map { SegmentTab(it.label) },
                selectedIndex = CatalogMode.entries.indexOf(state.mode),
                onSelect = { index ->
                    CatalogMode.entries.getOrNull(index)?.let(viewModel::selectMode)
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SOURCES.forEach { (label, source) ->
                    PillChip(
                        label = label,
                        selected = state.source == source,
                        onClick = { viewModel.selectSource(source) },
                    )
                }
            }

            if (visibleItems.isNotEmpty()) {
                Text(
                    text = "${visibleItems.size} anime ditampilkan",
                    color = TextMuted,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }

            when {
                state.loading && state.items.isEmpty() -> CatalogLoading()
                state.error != null && state.items.isEmpty() -> {
                    InfoBanner(
                        title = "Katalog belum bisa dimuat",
                        message = state.error.orEmpty(),
                        icon = Icons.Rounded.CloudOff,
                        accent = BrandPink,
                        actionLabel = "Coba lagi",
                        onAction = viewModel::retry,
                    )
                }
                state.items.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.Movie,
                    title = "Belum ada anime",
                    message = "Daftar ${state.mode.heading.lowercase()} sedang kosong. Coba muat ulang.",
                    actionLabel = "Muat ulang",
                    onAction = viewModel::retry,
                )
                visibleItems.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.Movie,
                    title = "Tidak ada anime dari ${state.source.orEmpty()}",
                    message = "Sumber ini belum mengirim kartu untuk daftar ini. " +
                        "Pilih Semua untuk melihat gabungan kedua situs.",
                    actionLabel = "Tampilkan semua",
                    onAction = { viewModel.selectSource(null) },
                )
                else -> PullRefresh(
                    refreshing = state.loading,
                    onRefresh = viewModel::retry,
                    modifier = Modifier.weight(1f),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visibleItems, key = { it.slug }) { item ->
                            CatalogCard(
                                item = item,
                                cover = state.covers[item.slug],
                                onClick = { viewModel.open(item) },
                            )
                        }

                        if (state.loadingMore) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                        color = BrandPrimary,
                                    )
                                }
                            }
                        } else if (!state.endReached) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                GlassButton(
                                    text = "Muat lebih banyak",
                                    onClick = viewModel::loadMore,
                                    icon = Icons.Rounded.Movie,
                                    modifier = Modifier.fillMaxWidth(),
                                    height = 46.dp,
                                )
                            }
                        }

                        state.error?.let { message ->
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = message,
                                    color = BrandPink,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Label and value pairs for the source filter; null means both sites. */
private val SOURCES: List<Pair<String, String?>> = listOf(
    "Semua" to null,
    "Samehadaku" to "Samehadaku",
    "Kuramanime" to "Kuramanime",
)

@Composable
private fun CatalogLoading() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(30.dp),
            strokeWidth = 2.5.dp,
            color = BrandPrimary,
        )
        Text(
            text = "Memuat katalog anime…",
            color = TextSecondary,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun CatalogCard(
    item: AnimeSearchResult,
    cover: Bitmap?,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
        ) {
            if (cover != null) {
                Image(
                    bitmap = cover.asImageBitmap(),
                    contentDescription = "Poster ${item.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = BrandPrimary.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Ink.copy(alpha = 0.80f)),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(BrandPink)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = item.type?.takeIf { it.isNotBlank() } ?: "HD",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            item.episodeLabel?.takeIf { it.isNotBlank() }?.let { label ->
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Ink.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = label,
                        color = TextPrimary,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = item.title,
            color = TextPrimary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.source.orEmpty(),
            color = TextMuted,
            fontSize = 9.5.sp,
            maxLines = 1,
        )
    }
}
