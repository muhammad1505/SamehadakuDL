package app.samehadaku.dl.presentation.home

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.R
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.data.playback.ContinueWatchingItem
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.CatalogMode
import app.samehadaku.dl.domain.model.DownloadState
import app.samehadaku.dl.domain.model.DownloadTask
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import app.samehadaku.dl.presentation.components.AppBottomBar
import app.samehadaku.dl.presentation.components.AppTab
import app.samehadaku.dl.presentation.components.CompactLayout
import app.samehadaku.dl.presentation.components.BrandMark
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.IconDot
import app.samehadaku.dl.presentation.components.PullRefresh
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.SectionHeader
import app.samehadaku.dl.presentation.components.StatusPill
import app.samehadaku.dl.presentation.components.pressable
import app.samehadaku.dl.presentation.theme.BrandAccent
import app.samehadaku.dl.presentation.theme.BrandDisplay
import app.samehadaku.dl.presentation.theme.BrandGold
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPink
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Ink
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.util.formatPlaybackClock
import java.util.Locale
import app.samehadaku.dl.core.EpisodeNumbers

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenCatalog: (CatalogMode) -> Unit,
    onOpenDetail: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenManualDownload: () -> Unit,
    onOpenContinueWatching: () -> Unit,
    onPlay: (String, String) -> Unit,
    onPlayStream: (String) -> Unit,
    onTabSelected: (AppTab) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.pruneStale() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                HomeEvent.OpenDetail -> onOpenDetail()
                is HomeEvent.PlayFile -> onPlay(event.folderName, event.fileName)
                is HomeEvent.PlayStream -> onPlayStream(event.episodeUrl)
                else -> Unit
            }
        }
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message -> snackbar.showSnackbar(message) }
    }

    ScreenScaffold(
        topBar = {
            HomeHeader(
                unreadNotifications = state.unreadNotifications,
                onOpenSearch = onOpenSearch,
                onOpenNotifications = onOpenNotifications,
                onOpenCalendar = onOpenCalendar,
            )
        },
        bottomBar = {
            AppBottomBar(
                selectedTab = AppTab.HOME,
                onTabSelected = onTabSelected,
            )
        },
        snackbarHostState = snackbar,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            PullRefresh(
                refreshing = state.catalogLoading,
                onRefresh = {
                    viewModel.refreshAnnouncement()
                    viewModel.refreshTodayReleases()
                    viewModel.refreshCatalog()
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(CompactLayout.itemSpacing),
                ) {
                    state.announcement?.let { announcement ->
                        AnnouncementTicker(text = announcement)
                    }

                    HomeHero(
                        onStart = onOpenManualDownload,
                    )

                    QuickActions(
                        onLatest = { onOpenCatalog(CatalogMode.LATEST) },
                        onPopular = { onOpenCatalog(CatalogMode.POPULAR) },
                        onManualDownload = onOpenManualDownload,
                        onFavorites = { onTabSelected(AppTab.SUBSCRIPTIONS) },
                        onSettings = { onTabSelected(AppTab.SETTINGS) },
                    )

                    if (state.continueWatching.isNotEmpty()) {
                        ContinueWatchingSection(
                            items = state.continueWatching,
                            covers = state.continueCovers,
                            onOpen = { item -> viewModel.openContinueWatching(item) },
                            onSeeAll = onOpenContinueWatching,
                        )
                    }

                    if (state.todayReleases.isNotEmpty()) {
                        TodayReleasesSection(
                            items = state.todayReleases,
                            onOpen = onOpenCalendar,
                        )
                    }

                    AnimeListSection(
                        items = state.catalog,
                        covers = state.catalogCovers,
                        loading = state.catalogLoading,
                        error = state.catalogError,
                        onOpen = viewModel::openAnime,
                        onSeeAll = { onOpenCatalog(CatalogMode.LATEST) },
                        onRetry = viewModel::refreshCatalog,
                    )

                    // Leave room so the last item can scroll clear of the floating card.
                    Spacer(
                        Modifier.height(if (state.activeDownload != null) 72.dp else 12.dp),
                    )
                }
            }

            state.activeDownload?.let { task ->
                DownloadProgressCard(
                    task = task,
                    onOpenQueue = onOpenQueue,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeHeader(
    unreadNotifications: Int,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenCalendar: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark(size = 46.dp)
        Spacer(Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = TextPrimary,
                            fontFamily = BrandDisplay,
                            fontWeight = FontWeight.Bold,
                        ),
                    ) { append("Sa") }
                    withStyle(
                        SpanStyle(
                            color = BrandPink,
                            fontFamily = BrandDisplay,
                            fontWeight = FontWeight.Bold,
                        ),
                    ) { append("Kura") }
                },
                fontSize = 25.sp,
                lineHeight = 27.sp,
                letterSpacing = (-0.6).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Anime Downloader & Player",
                color = TextSecondary,
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(5.dp))
        HeaderAction(
            icon = Icons.Rounded.Search,
            contentDescription = "Cari anime",
            onClick = onOpenSearch,
        )
        Spacer(Modifier.width(6.dp))
        HeaderAction(
            icon = Icons.Rounded.CalendarMonth,
            contentDescription = "Jadwal anime",
            onClick = onOpenCalendar,
        )
        Spacer(Modifier.width(6.dp))
        HeaderAction(
            icon = Icons.Rounded.NotificationsNone,
            contentDescription = "Notifikasi",
            onClick = onOpenNotifications,
            badgeCount = unreadNotifications,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnnouncementTicker(text: String) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = "Pengumuman jadwal",
                tint = BrandGold,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    velocity = 26.dp,
                ).weight(1f),
            )
        }
    }
}

@Composable
private fun HeaderAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    badgeCount: Int = 0,
) {
    val shape = RoundedCornerShape(13.dp)
    Box {
        Box(
            modifier = Modifier
                .pressable(role = Role.Button, pressedScale = 0.92f, onClick = onClick)
                .size(38.dp)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = TextPrimary,
                modifier = Modifier.size(19.dp),
            )
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(BrandPink),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                    color = Color.White,
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun HomeHero(
    onStart: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Ink.copy(alpha = 0.42f))
                    .border(1.dp, BrandGold.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_crown),
                    contentDescription = null,
                    tint = BrandGold,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "PREMIUM DOWNLOADER",
                    color = BrandGold,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
            }
            Spacer(Modifier.weight(1f))
            StatusPill(
                text = "Siap",
                color = BrandMint,
                icon = Icons.Rounded.Check,
            )
        }

        Spacer(Modifier.height(5.dp))

        Text(
            text = "Nonton & Download",
            color = TextPrimary,
            fontSize = 17.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            fontStyle = FontStyle.Italic,
            letterSpacing = (-0.3).sp,
        )
        Text(
            text = "Anime Favoritmu",
            style = TextStyle(
                brush = Brush.horizontalGradient(
                    listOf(BrandPink, BrandPrimary, BrandAccent),
                ),
                fontSize = 30.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                letterSpacing = (-0.8).sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "Dalam Satu Aplikasi",
            color = TextPrimary,
            fontSize = 16.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            fontStyle = FontStyle.Italic,
            letterSpacing = (-0.2).sp,
        )

        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier
                .widthIn(max = 220.dp)
                .fillMaxWidth()
                .height(44.dp)
                .pressable(role = Role.Button, pressedScale = 0.97f, onClick = onStart)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF7B2BFF), BrandPrimary, BrandPink),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(50))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Mulai Sekarang",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Icon(
                imageVector = Icons.Rounded.ArrowForward,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun QuickActions(
    onLatest: () -> Unit,
    onPopular: () -> Unit,
    onManualDownload: () -> Unit,
    onFavorites: () -> Unit,
    onSettings: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            QuickAction(
                icon = Icons.Rounded.NewReleases,
                label = "Anime Terbaru",
                accent = BrandPink,
                onClick = onLatest,
                modifier = Modifier.weight(1f),
            )
            QuickAction(
                icon = Icons.Rounded.LocalFireDepartment,
                label = "Anime Populer",
                accent = BrandGold,
                onClick = onPopular,
                modifier = Modifier.weight(1f),
            )
            QuickAction(
                icon = Icons.Rounded.CloudDownload,
                label = "Download Manager",
                accent = BrandPrimary,
                onClick = onManualDownload,
                modifier = Modifier.weight(1f),
            )
            QuickAction(
                icon = Icons.Rounded.Star,
                label = "Daftar Favorit",
                accent = Color(0xFFFF7AD9),
                onClick = onFavorites,
                modifier = Modifier.weight(1f),
            )
            QuickAction(
                icon = Icons.Rounded.Settings,
                label = "Pengaturan",
                accent = BrandAccent,
                onClick = onSettings,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .pressable(role = Role.Button, pressedScale = 0.93f, onClick = onClick)
            .padding(horizontal = 1.dp, vertical = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.13f)),
                    ),
                )
                .border(1.dp, accent.copy(alpha = 0.44f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = TextPrimary.copy(alpha = 0.95f),
            fontSize = 8.5.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TodayReleasesSection(
    items: List<ReleaseScheduleItem>,
    onOpen: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        SectionHeader(
            title = "Rilis hari ini",
            icon = Icons.Rounded.CalendarMonth,
            action = "Lihat jadwal",
            onAction = onOpen,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 2.dp),
        ) {
            items(items) { item ->
                TodayReleaseCard(item = item, onClick = onOpen)
            }
        }
    }
}

@Composable
private fun TodayReleaseCard(
    item: ReleaseScheduleItem,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = Modifier
            .width(148.dp)
            .height(72.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(10.dp),
        onClick = onClick,
    ) {
        Text(
            text = item.title,
            color = TextPrimary,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = listOfNotNull(
                item.time?.takeIf { it.isNotBlank() } ?: "Jam belum pasti",
                item.episode?.takeIf { it.isNotBlank() },
            ).joinToString(" • "),
            color = BrandMint,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ContinueWatchingSection(
    items: List<ContinueWatchingItem>,
    covers: Map<String, Bitmap?>,
    onOpen: (ContinueWatchingItem) -> Unit,
    onSeeAll: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        SectionHeader(
            title = "Lanjut Nonton",
            icon = Icons.Rounded.PlayArrow,
            action = "Lihat Semua",
            onAction = onSeeAll,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 2.dp),
        ) {
            items(items, key = { it.key }) { item ->
                ContinueWatchingCard(
                    item = item,
                    cover = covers[item.key],
                    onClick = { onOpen(item) },
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: ContinueWatchingItem,
    cover: Bitmap?,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(136.dp)
            .pressable(
                role = Role.Button,
                pressedScale = 0.96f,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        listOf(BrandPrimary.copy(alpha = 0.5f), BrandPink.copy(alpha = 0.35f)),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
        ) {
            if (cover != null) {
                Image(
                    bitmap = cover.asImageBitmap(),
                    contentDescription = "Cover ${item.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(22.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Ink.copy(alpha = 0.86f)),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(BrandPink.copy(alpha = 0.86f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Putar episode",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.BottomCenter)
                    .background(Color.White.copy(alpha = 0.16f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(item.fraction.coerceAtLeast(0.03f))
                        .fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(BrandPrimary, BrandPink))),
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.title,
            color = TextPrimary,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = buildList {
                add(item.episodeLabel)
                if (item.positionMs > 0L) add(formatPlaybackClock(item.positionMs))
                if (item.durationMs > 0L) add("${(item.fraction * 100).toInt()}%")
            }.joinToString(" • "),
            color = BrandMint,
            fontSize = 8.5.sp,
            lineHeight = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AnimeListSection(
    items: List<AnimeSearchResult>,
    covers: Map<String, Bitmap?>,
    loading: Boolean,
    error: String?,
    onOpen: (AnimeSearchResult) -> Unit,
    onSeeAll: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeader(
            title = "Daftar Anime",
            icon = Icons.Rounded.Star,
            action = "Lihat Semua",
            onAction = onSeeAll,
        )

        when {
            loading && items.isEmpty() -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(120.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)),
                    )
                }
            }

            items.isEmpty() -> GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconDot(icon = Icons.Rounded.Movie, size = 34.dp, tint = BrandPink)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = error ?: "Daftar anime belum tersedia.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Coba lagi",
                        color = BrandPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .pressable(pressedScale = 0.94f, onClick = onRetry)
                            .clip(RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }

            else -> LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 2.dp),
            ) {
                items(items, key = { it.url }) { item ->
                    AnimePosterCard(
                        item = item,
                        cover = covers[item.slug],
                        onClick = { onOpen(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimePosterCard(
    item: AnimeSearchResult,
    cover: Bitmap?,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(88.dp)
            .pressable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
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
                    tint = BrandPrimary.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(22.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Ink.copy(alpha = 0.86f)),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(BrandPink)
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = item.type?.takeIf { it.isNotBlank() } ?: "HD",
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            item.episodeLabel?.takeIf { it.isNotBlank() }?.let { label ->
                Text(
                    text = label,
                    color = TextPrimary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.title,
            color = TextPrimary,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.source ?: "Anime",
            color = TextMuted,
            fontSize = 8.5.sp,
            lineHeight = 10.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun DownloadProgressCard(
    task: DownloadTask,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = task.fileName ?: "${Names.fromSlug(task.animeSlug)} Ep ${EpisodeNumbers.format(task.episodeNumber)}"
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .pressable(role = Role.Button, pressedScale = 0.99f, onClick = onOpenQueue),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 10.dp),
        highlighted = true,
        glow = true,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BrandPrimary.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = BrandPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(9.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Proses Download",
                        color = TextPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatSpeed(task.speedBytesPerSecond),
                        color = BrandPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = title,
                    color = TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(task.progress.coerceIn(0f, 1f))
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(BrandPrimary, BrandPink)),
                                ),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${(task.progress * 100).toInt()}%",
                        color = TextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.width(9.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(BrandPrimary.copy(alpha = 0.20f))
                    .border(1.dp, BrandPrimary.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (task.state == DownloadState.PAUSED) {
                        Icons.Rounded.PlayArrow
                    } else {
                        Icons.Rounded.Pause
                    },
                    contentDescription = "Buka unduhan",
                    tint = BrandPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun formatSpeed(bytesPerSecond: Long): String = when {
    bytesPerSecond <= 0L -> "Menyiapkan…"
    bytesPerSecond >= 1024L * 1024L -> String.format(
        Locale.US,
        "%.1f MB/s",
        bytesPerSecond / (1024.0 * 1024.0),
    )
    else -> String.format(Locale.US, "%.0f KB/s", bytesPerSecond / 1024.0)
}
