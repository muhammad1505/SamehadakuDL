package app.samehadaku.dl.presentation.home

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.R
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.CatalogMode
import app.samehadaku.dl.domain.model.DownloadState
import app.samehadaku.dl.domain.model.DownloadTask
import app.samehadaku.dl.presentation.components.AppBottomBar
import app.samehadaku.dl.presentation.components.AppTab
import app.samehadaku.dl.presentation.components.BrandMark
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.GlassTextField
import app.samehadaku.dl.presentation.components.GradientButton
import app.samehadaku.dl.presentation.components.IconDot
import app.samehadaku.dl.presentation.components.InfoBanner
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.SectionHeader
import app.samehadaku.dl.presentation.components.StatusPill
import app.samehadaku.dl.presentation.components.TinyStatusDot
import app.samehadaku.dl.presentation.components.pressable
import app.samehadaku.dl.presentation.theme.BrandAccent
import app.samehadaku.dl.presentation.theme.BrandGold
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPink
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Danger
import app.samehadaku.dl.presentation.theme.Ink
import app.samehadaku.dl.presentation.theme.SlateSurface
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.theme.Warning
import app.samehadaku.dl.presentation.util.prettyTitleFromUrl
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    onOpenEpisodes: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenCloudflare: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenCatalog: (CatalogMode) -> Unit,
    onOpenDetail: () -> Unit,
    onOpenQueue: () -> Unit,
    onPlay: (String, String) -> Unit,
    onTabSelected: (AppTab) -> Unit,
    verified: Boolean,
    onVerifiedHandled: () -> Unit,
    sharedUrl: String? = null,
    onSharedUrlConsumed: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var confirmClearRecent by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                HomeEvent.OpenEpisodes -> onOpenEpisodes()
                HomeEvent.OpenQuality -> onOpenQuality()
                HomeEvent.OpenDetail -> onOpenDetail()
            }
        }
    }

    LaunchedEffect(verified) {
        if (verified) {
            onVerifiedHandled()
            viewModel.onVerifiedReturned()
        }
    }

    LaunchedEffect(sharedUrl) {
        val url = sharedUrl?.trim().orEmpty()
        if (url.isNotEmpty()) {
            viewModel.onUrlChange(url)
            viewModel.detect()
            onSharedUrlConsumed()
        }
    }

    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissError()
    }

    fun startDetection() {
        if (state.loading) return
        keyboard?.hide()
        focusManager.clearFocus()
        viewModel.detect()
    }

    fun pasteAndDetect() {
        val text = clipboard.getText()?.text?.trim().orEmpty()
        if (!looksLikeUrl(text)) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Clipboard kosong atau bukan link Samehadaku. Salin link dulu, ya.",
                )
            }
            return
        }
        viewModel.onUrlChange(text)
        startDetection()
    }

    fun handleUrlChange(value: String) {
        val previous = state.url
        viewModel.onUrlChange(value)
        if (state.loading) return
        val inserted = value.trim().length - previous.trim().length
        if (inserted >= 8 && looksLikeUrl(value) && value.trim() != previous.trim()) {
            startDetection()
        }
    }

    if (confirmClearRecent) {
        AlertDialog(
            onDismissRequest = { confirmClearRecent = false },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Bersihkan riwayat URL?") },
            text = {
                Text(
                    "Semua URL terakhir akan dihapus dari beranda. Unduhan dan koleksi " +
                        "tidak terpengaruh.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearRecent = false
                        viewModel.clearRecentUrls()
                    },
                ) {
                    Text("Bersihkan", color = Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearRecent = false }) {
                    Text("Batal", color = TextSecondary)
                }
            },
        )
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
        snackbarHostState = snackbarHostState,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            state.announcement?.let { announcement ->
                AnnouncementTicker(text = announcement)
            }

            HomeHero(
                onStart = onOpenSearch,
                onOpenQueue = onOpenQueue,
            )

            QuickActions(
                onLatest = { onOpenCatalog(CatalogMode.LATEST) },
                onPopular = { onOpenCatalog(CatalogMode.POPULAR) },
                onDownloads = onOpenQueue,
                onFavorites = { onTabSelected(AppTab.SUBSCRIPTIONS) },
                onSettings = { onTabSelected(AppTab.SETTINGS) },
            )

            state.latestDownload?.let { task ->
                ContinueWatchingSection(
                    task = task,
                    cover = state.downloadCover,
                    onOpen = { fileName -> onPlay(task.animeSlug, fileName) },
                    onSeeAll = onOpenQueue,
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

            state.activeDownload?.let { task ->
                DownloadProgressCard(task = task, onOpenQueue = onOpenQueue)
            }

            LinkComposerCard(
                url = state.url,
                loading = state.loading,
                onUrlChange = ::handleUrlChange,
                onClear = { viewModel.onUrlChange("") },
                onPaste = { pasteAndDetect() },
                onStart = ::startDetection,
            )

            if (state.loading) {
                DetectingStrip()
            }

            if (state.needsVerification) {
                InfoBanner(
                    title = "Verifikasi Cloudflare diperlukan",
                    message = "Buka halaman verifikasi, tunggu hingga selesai, lalu deteksi lagi.",
                    icon = Icons.Rounded.CloudOff,
                    accent = Warning,
                    actionLabel = "Buka verifikasi",
                    onAction = {
                        viewModel.prepareVerification()
                        onOpenCloudflare()
                    },
                )
            }

            if (state.recentUrls.isNotEmpty()) {
                RecentUrlsSection(
                    urls = state.recentUrls,
                    onUse = { url ->
                        viewModel.onUrlChange(url)
                        startDetection()
                    },
                    onRemove = viewModel::removeRecentUrl,
                    onClear = { confirmClearRecent = true },
                )
            }

            TipsCard()

            // Breathing room so the artwork horizon stays visible under the content.
            Spacer(Modifier.height(14.dp))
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
                            fontWeight = FontWeight.ExtraBold,
                            fontStyle = FontStyle.Italic,
                        ),
                    ) { append("Sa") }
                    withStyle(
                        SpanStyle(
                            color = BrandPink,
                            fontWeight = FontWeight.ExtraBold,
                            fontStyle = FontStyle.Italic,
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
                text = "Anime Streaming & Downloader",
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
        shape = RoundedCornerShape(15.dp),
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = "Pengumuman jadwal",
                tint = BrandGold,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(7.dp))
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
    onOpenQueue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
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
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_crown),
                    contentDescription = null,
                    tint = BrandGold,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = "PREMIUM DOWNLOADER",
                    color = BrandGold,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                )
            }
            Spacer(Modifier.weight(1f))
            StatusPill(
                text = "Siap",
                color = BrandMint,
                icon = Icons.Rounded.Check,
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Nonton & Download",
            color = TextPrimary,
            fontSize = 23.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            fontStyle = FontStyle.Italic,
            letterSpacing = (-0.4).sp,
        )
        Text(
            text = "Anime",
            style = TextStyle(
                brush = Brush.horizontalGradient(
                    listOf(BrandPink, BrandPrimary, BrandAccent),
                ),
                fontSize = 38.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                letterSpacing = (-1).sp,
            ),
        )
        Text(
            text = "Favoritmu",
            color = TextPrimary,
            fontSize = 38.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.ExtraBold,
            fontStyle = FontStyle.Italic,
            letterSpacing = (-1).sp,
        )
        Text(
            text = "Dalam Satu Aplikasi",
            color = TextPrimary,
            fontSize = 21.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.ExtraBold,
            fontStyle = FontStyle.Italic,
            letterSpacing = (-0.3).sp,
        )

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Streaming, unduh episode, dan pantau anime favorit dari Samehadaku " +
                "maupun Kuramanime.",
            color = TextSecondary,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 300.dp),
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .widthIn(max = 250.dp)
                .fillMaxWidth()
                .height(50.dp)
                .pressable(role = Role.Button, pressedScale = 0.97f, onClick = onStart)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF7B2BFF), BrandPrimary, BrandPink),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(50))
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(27.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(9.dp))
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
                modifier = Modifier.size(17.dp),
            )
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .pressable(pressedScale = 0.96f, onClick = onOpenQueue)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = BrandPink.copy(alpha = 0.9f),
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "Unduhan berjalan otomatis di latar belakang",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun QuickActions(
    onLatest: () -> Unit,
    onPopular: () -> Unit,
    onDownloads: () -> Unit,
    onFavorites: () -> Unit,
    onSettings: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                icon = Icons.Rounded.Download,
                label = "Download Manager",
                accent = BrandPrimary,
                onClick = onDownloads,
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
            .padding(horizontal = 1.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(43.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.13f)),
                    ),
                )
                .border(1.dp, accent.copy(alpha = 0.44f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = TextPrimary.copy(alpha = 0.95f),
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ContinueWatchingSection(
    task: DownloadTask,
    cover: Bitmap?,
    onOpen: (String) -> Unit,
    onSeeAll: () -> Unit,
) {
    val fileName = task.fileName
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        SectionHeader(
            title = "Lanjut Nonton",
            icon = Icons.Rounded.PlayArrow,
            action = "Lihat Semua",
            onAction = onSeeAll,
        )
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (fileName != null) {
                        Modifier.pressable(
                            role = Role.Button,
                            pressedScale = 0.985f,
                            onClick = { onOpen(fileName) },
                        )
                    } else {
                        Modifier
                    },
                ),
            shape = RoundedCornerShape(20.dp),
            contentPadding = PaddingValues(9.dp),
            highlighted = true,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 92.dp, height = 76.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(BrandPrimary.copy(alpha = 0.5f), BrandPink.copy(alpha = 0.35f)),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (cover != null) {
                        Image(
                            bitmap = cover.asImageBitmap(),
                            contentDescription = "Cover ${Names.fromSlug(task.animeSlug)}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Ink.copy(alpha = 0.30f)),
                                ),
                            ),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = Names.fromSlug(task.animeSlug),
                        color = TextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Episode ${task.episodeNumber} • ${task.resolution} • ${task.format.label}",
                        color = TextSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(BrandPrimary, BrandPink)),
                                ),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Siap ditonton",
                            color = BrandMint,
                            fontSize = 9.5.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        Text(
                            text = "100%",
                            color = TextPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(BrandPink, BrandPrimary)),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Putar episode",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            title = "Daftar Anime",
            icon = Icons.Rounded.Star,
            action = "Lihat Semua",
            onAction = onSeeAll,
        )

        when {
            loading && items.isEmpty() -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.68f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)),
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
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(end = 2.dp),
            ) {
                items(items, key = { it.slug }) { item ->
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
            .width(104.dp)
            .pressable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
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
                    tint = BrandPrimary.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(26.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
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
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(BrandPink)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = item.type?.takeIf { it.isNotBlank() } ?: "HD",
                    color = Color.White,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            item.episodeLabel?.takeIf { it.isNotBlank() }?.let { label ->
                Text(
                    text = label,
                    color = TextPrimary,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = item.title,
            color = TextPrimary,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.source ?: "Kuramanime",
            color = TextMuted,
            fontSize = 9.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun DownloadProgressCard(
    task: DownloadTask,
    onOpenQueue: () -> Unit,
) {
    val title = task.fileName ?: "${Names.fromSlug(task.animeSlug)} Ep ${task.episodeNumber}"
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(role = Role.Button, pressedScale = 0.99f, onClick = onOpenQueue),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 10.dp),
        highlighted = true,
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

@Composable
private fun LinkComposerCard(
    url: String,
    loading: Boolean,
    onUrlChange: (String) -> Unit,
    onClear: () -> Unit,
    onPaste: () -> Unit,
    onStart: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(14.dp),
        glow = true,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconDot(
                icon = Icons.Rounded.Link,
                size = 36.dp,
                tint = BrandPink,
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tempel URL",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Link satuan atau daftar (multi-link)",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            StatusPill(
                text = "Otomatis",
                color = BrandMint,
                icon = Icons.Rounded.AutoAwesome,
            )
        }

        Spacer(Modifier.height(10.dp))

        GlassTextField(
            value = url,
            onValueChange = onUrlChange,
            placeholder = "https://samehadaku.email/anime/...",
            leadingIcon = Icons.Rounded.Link,
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (url.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .pressable(
                                    enabled = !loading,
                                    onClickLabel = "Kosongkan link",
                                    pressedScale = 0.90f,
                                    onClick = onClear,
                                )
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "×",
                                color = TextMuted,
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    PasteAction(enabled = !loading, onClick = onPaste)
                }
            },
            enabled = !loading,
            minHeight = 48.dp,
            maxLines = 1,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onStart() }),
        )

        Spacer(Modifier.height(10.dp))

        GradientButton(
            text = "Mulai Download",
            onClick = onStart,
            icon = Icons.Rounded.Download,
            enabled = url.isNotBlank(),
            loading = loading,
            modifier = Modifier.fillMaxWidth(),
            height = 50.dp,
        )

        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "Link akan diproses dan episode terdeteksi otomatis.",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DetectingStrip() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape),
            color = BrandPrimary,
            trackColor = Color.White.copy(alpha = 0.08f),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            TinyStatusDot(color = BrandPrimary)
            Text(
                text = "Mendeteksi episode dan kualitas…",
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun TipsCard() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(14.dp),
        onClick = { expanded = !expanded },
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconDot(
                icon = Icons.Rounded.Bolt,
                size = 40.dp,
                tint = BrandMint,
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Tips Mengunduh",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Kamu bisa menempel 1 link atau banyak link sekaligus " +
                        "(daftar episode) untuk mengunduh secara otomatis.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                AnimatedVisibility(visible = expanded) {
                    Text(
                        text = "Ikuti anime di tab Langganan supaya episode baru masuk " +
                            "antrean sendiri, dan biarkan kualitas menyesuaikan bila " +
                            "server pilihan tidak tersedia.",
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = if (expanded) "Sembunyikan tips" else "Lihat tips lain",
                tint = TextSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(if (expanded) 90f else 0f),
            )
        }
    }
}

@Composable
private fun RecentUrlsSection(
    urls: List<String>,
    onUse: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = BrandPrimary,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "URL Terakhir",
                color = TextPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Bersihkan",
                color = BrandPrimary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .pressable(pressedScale = 0.94f, onClick = onClear)
                    .clip(RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            urls.take(5).forEach { url ->
                RecentUrlChip(
                    url = url,
                    onUse = { onUse(url) },
                    onRemove = { onRemove(url) },
                )
            }
        }
    }
}

@Composable
private fun RecentUrlChip(
    url: String,
    onUse: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .pressable(pressedScale = 0.97f, onClick = onUse)
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(start = 9.dp, end = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.AccessTime,
            contentDescription = null,
            tint = BrandAccent,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = prettyTitleFromUrl(url),
            color = TextPrimary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 132.dp),
        )
        Box(
            modifier = Modifier
                .pressable(
                    onClickLabel = "Hapus dari riwayat",
                    pressedScale = 0.88f,
                    onClick = onRemove,
                )
                .size(26.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Hapus dari riwayat",
                tint = TextMuted,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

@Composable
private fun PasteAction(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = Modifier
            .pressable(enabled = enabled, pressedScale = 0.94f, onClick = onClick)
            .height(36.dp)
            .clip(shape)
            .background(
                if (enabled) {
                    Brush.horizontalGradient(
                        listOf(BrandPrimary, BrandPink),
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.06f)),
                    )
                },
            )
            .then(
                if (enabled) {
                    Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), shape)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.ContentPaste,
            contentDescription = null,
            tint = if (enabled) Color.White else TextMuted,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = "Tempel",
            color = if (enabled) Color.White else TextMuted,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun looksLikeUrl(value: String): Boolean {
    val trimmed = value.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        ("samehadaku" in trimmed.lowercase() && trimmed.contains('.'))
}
