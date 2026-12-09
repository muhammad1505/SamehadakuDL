package app.samehadaku.dl.presentation.manualdownload

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.GlassTextField
import app.samehadaku.dl.presentation.components.GradientButton
import app.samehadaku.dl.presentation.components.IconDot
import app.samehadaku.dl.presentation.components.InfoBanner
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.components.StatusPill
import app.samehadaku.dl.presentation.components.pressable
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPink
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Danger
import app.samehadaku.dl.presentation.theme.SlateSurface
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.theme.Warning
import app.samehadaku.dl.presentation.util.prettyTitleFromUrl
import kotlinx.coroutines.launch

@Composable
fun ManualDownloadScreen(
    onBack: () -> Unit,
    onOpenEpisodes: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenCloudflare: () -> Unit,
    verified: Boolean = false,
    onVerifiedHandled: () -> Unit = {},
    viewModel: ManualDownloadViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var confirmClearRecent by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                ManualDownloadEvent.OpenEpisodes -> onOpenEpisodes()
                ManualDownloadEvent.OpenQuality -> onOpenQuality()
            }
        }
    }

    LaunchedEffect(verified) {
        if (verified) {
            onVerifiedHandled()
            viewModel.onVerifiedReturned()
        }
    }

    fun start() {
        keyboard?.hide()
        viewModel.detect()
    }

    fun pasteAndDetect() {
        val text = clipboard.getText()?.text?.trim().orEmpty()
        if (!looksLikeUrl(text)) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Clipboard kosong atau bukan link anime. Salin link dulu, ya.",
                )
            }
            return
        }
        viewModel.onUrlChange(text)
        start()
    }

    if (confirmClearRecent) {
        AlertDialog(
            onDismissRequest = { confirmClearRecent = false },
            containerColor = SlateSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Bersihkan riwayat URL?") },
            text = { Text("Daftar URL terakhir akan dihapus. Unduhan dan koleksi tetap aman.") },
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
            ScreenTopBar(
                title = "Download Manager",
                subtitle = "Tempel link anime atau episode",
                onBack = onBack,
            )
        },
        snackbarHostState = snackbarHostState,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(14.dp),
                glow = true,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconDot(icon = Icons.Rounded.Link, size = 38.dp, tint = BrandPink)
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tempel URL",
                            color = TextPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Link satuan, daftar episode, atau hasil bagikan",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    StatusPill(text = "Otomatis", color = BrandMint)
                }

                Spacer(Modifier.height(10.dp))

                GlassTextField(
                    value = state.url,
                    onValueChange = viewModel::onUrlChange,
                    placeholder = "https://samehadaku.li/anime/...",
                    leadingIcon = Icons.Rounded.Link,
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.url.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .pressable(
                                            enabled = !state.loading,
                                            onClickLabel = "Kosongkan link",
                                            pressedScale = 0.90f,
                                            onClick = { viewModel.onUrlChange("") },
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
                            PasteButton(enabled = !state.loading, onClick = ::pasteAndDetect)
                        }
                    },
                    enabled = !state.loading,
                    minHeight = 48.dp,
                    maxLines = 1,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { start() }),
                )

                Spacer(Modifier.height(10.dp))

                GradientButton(
                    text = "Mulai Download",
                    onClick = ::start,
                    icon = Icons.Rounded.Download,
                    enabled = state.url.isNotBlank(),
                    loading = state.loading,
                    modifier = Modifier.fillMaxWidth(),
                    height = 50.dp,
                )

                if (state.loading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape),
                        color = BrandPrimary,
                        trackColor = Color.White.copy(alpha = 0.08f),
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Mendeteksi episode dan kualitas…",
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            if (state.needsVerification) {
                Spacer(Modifier.height(10.dp))
                InfoBanner(
                    title = "Verifikasi Cloudflare diperlukan",
                    message = "Buka halaman verifikasi, tunggu sampai selesai, lalu coba lagi.",
                    icon = Icons.Rounded.CloudOff,
                    accent = Warning,
                    actionLabel = "Buka verifikasi",
                    onAction = {
                        viewModel.prepareVerification()
                        onOpenCloudflare()
                    },
                )
            }

            state.error?.let { error ->
                Spacer(Modifier.height(10.dp))
                InfoBanner(
                    title = "Link belum bisa diproses",
                    message = error,
                    icon = Icons.Rounded.ErrorOutline,
                    accent = BrandPink,
                    actionLabel = "Coba lagi",
                    onAction = viewModel::detect,
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 14.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = BrandPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "URL Terakhir",
                            color = TextPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.recentUrls.isNotEmpty()) {
                            Text(
                                text = "Bersihkan",
                                color = BrandPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .pressable(
                                        pressedScale = 0.94f,
                                        onClick = { confirmClearRecent = true },
                                    )
                                    .clip(RoundedCornerShape(50))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                if (state.recentUrls.isEmpty()) {
                    item {
                        Text(
                            text = "Belum ada URL. Link yang pernah dideteksi akan muncul di sini.",
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                } else {
                    items(state.recentUrls, key = { it }) { url ->
                        RecentUrlRow(
                            url = url,
                            onUse = { viewModel.useRecent(url) },
                            onRemove = { viewModel.removeRecentUrl(url) },
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    TipsCard()
                }
            }
        }
    }
}

@Composable
private fun RecentUrlRow(
    url: String,
    onUse: () -> Unit,
    onRemove: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp),
        onClick = onUse,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AccessTime,
                contentDescription = null,
                tint = BrandPrimary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prettyTitleFromUrl(url),
                    color = TextPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = url,
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .pressable(
                        onClickLabel = "Hapus dari riwayat",
                        pressedScale = 0.88f,
                        onClick = onRemove,
                    )
                    .size(30.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hapus dari riwayat",
                    tint = TextMuted,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun TipsCard() {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconDot(icon = Icons.Rounded.TipsAndUpdates, size = 34.dp, tint = BrandMint)
            Spacer(Modifier.width(9.dp))
            Text(
                text = "Tips Mengunduh",
                color = TextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(9.dp))
        TipLine("Tempel halaman anime untuk memilih beberapa episode sekaligus.")
        TipLine("Bisa juga menempel satu link episode bila hanya ingin file itu.")
        TipLine("Atur format, kualitas, server, dan jumlah unduhan paralel di Pengaturan.")
    }
}

@Composable
private fun TipLine(text: String) {
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(BrandPink),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = TextSecondary,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun PasteButton(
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
                    Brush.horizontalGradient(listOf(BrandPrimary, BrandPink))
                } else {
                    Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.06f)),
                    )
                },
            )
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.08f),
                shape = shape,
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
        ("samehadaku" in trimmed.lowercase() && trimmed.contains('.')) ||
        ("kuramanime" in trimmed.lowercase() && trimmed.contains('.'))
}
