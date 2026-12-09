package app.samehadaku.dl.presentation.stream

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.domain.model.StreamHostLink
import app.samehadaku.dl.presentation.components.EmptyState
import app.samehadaku.dl.presentation.components.GlassButton
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.GradientButton
import app.samehadaku.dl.presentation.components.InfoBanner
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.theme.Warning

/**
 * Picks the server an episode is streamed from.
 *
 * The download hosts (Pixeldrain, kDrive, Google Drive, Dropbox, ...) hold the actual
 * video file, so the chosen server is resolved and played by the app's own
 * [app.samehadaku.dl.presentation.player.PlayerScreen] — the same player used for
 * downloaded episodes. The site's embed in a WebView is only a fallback when no host
 * can be played; the full episode page is never loaded.
 */
@Composable
fun StreamScreen(
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
    viewModel: StreamViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            if (event == StreamEvent.OpenPlayer) onOpenPlayer()
        }
    }

    BackHandler {
        if (state.showEmbed) {
            val current = webView
            if (current != null && current.canGoBack()) current.goBack() else viewModel.showEmbed(false)
        } else {
            onBack()
        }
    }

    ScreenScaffold(
        topBar = {
            ScreenTopBar(
                title = if (state.showEmbed) "Player situs" else "Pilih Server",
                subtitle = viewModel.subtitle,
                onBack = {
                    if (state.showEmbed) viewModel.showEmbed(false) else onBack()
                },
                actions = {
                    val source = state.source
                    if (source != null) {
                        if (state.showEmbed) {
                            GlassIconButton(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "Muat ulang player",
                                onClick = { webView?.reload() },
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.OpenInNew,
                            contentDescription = "Buka di browser",
                            onClick = { openInBrowser(context, source.pageUrl) },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val source = state.source
            when {
                state.showEmbed && source != null -> StreamWebView(
                    url = source.playUrl,
                    onCreated = { webView = it },
                    modifier = Modifier.fillMaxSize(),
                )

                state.loading -> CircularProgressIndicator(
                    color = BrandPrimary,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .size(34.dp)
                        .align(Alignment.Center),
                )

                source == null -> EmptyState(
                    modifier = Modifier.align(Alignment.Center),
                    icon = Icons.Rounded.CloudOff,
                    title = "Server tidak tersedia",
                    message = state.error ?: "Halaman episode tidak bisa dibaca.",
                    actionLabel = "Coba lagi",
                    onAction = viewModel::load,
                )

                else -> ServerList(
                    state = state,
                    onAuto = viewModel::playBest,
                    onSelect = viewModel::play,
                    onEmbed = { viewModel.showEmbed(true) },
                    onBrowser = { openInBrowser(context, source.pageUrl) },
                )
            }
        }
    }
}

@Composable
private fun ServerList(
    state: StreamUiState,
    onAuto: () -> Unit,
    onSelect: (StreamHostLink) -> Unit,
    onEmbed: () -> Unit,
    onBrowser: () -> Unit,
) {
    val source = state.source ?: return
    val resolving = state.options.any { it.status == StreamHostStatus.RESOLVING }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        state.error?.let { message ->
            InfoBanner(
                title = "Belum bisa diputar",
                message = message,
                icon = Icons.Rounded.CloudOff,
                accent = Warning,
            )
        }

        if (state.options.isEmpty()) {
            InfoBanner(
                title = "Tidak ada server unduhan",
                message = "Episode ini tidak menyertakan tautan host yang bisa diputar. " +
                    "Pakai player situs atau buka di browser.",
                icon = Icons.Rounded.Language,
                accent = Warning,
            )
        } else {
            Text(
                text = "Pilih server",
                color = TextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Video diputar dari host unduhan, jadi tidak perlu menunggu " +
                    "unduhan selesai.",
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            GradientButton(
                text = "Putar server terbaik",
                onClick = onAuto,
                icon = Icons.Rounded.PlayArrow,
                enabled = !resolving,
                loading = state.autoResolving,
                modifier = Modifier.fillMaxWidth(),
                height = 46.dp,
            )
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column {
                    state.options.forEach { option ->
                        ServerRow(
                            option = option,
                            enabled = !resolving,
                            onSelect = { onSelect(option.link) },
                        )
                    }
                }
            }
        }

        if (source.embedded) {
            GlassButton(
                text = "Putar player situs",
                onClick = onEmbed,
                icon = Icons.Rounded.Language,
                modifier = Modifier.fillMaxWidth(),
                height = 46.dp,
                tint = BrandMint,
            )
        }

        GlassButton(
            text = "Buka di browser",
            onClick = onBrowser,
            icon = Icons.Rounded.OpenInNew,
            modifier = Modifier.fillMaxWidth(),
            height = 46.dp,
            tint = TextSecondary,
        )
    }
}

@Composable
private fun ServerRow(
    option: StreamHostOption,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onSelect() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.link.host.label,
                color = TextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = when (option.status) {
                    StreamHostStatus.RESOLVING -> "Menyiapkan tautan…"
                    StreamHostStatus.FAILED -> "Gagal diputar, ketuk untuk coba lagi"
                    else -> "${option.link.resolution} • ${option.link.format.label}"
                },
                color = if (option.status == StreamHostStatus.FAILED) Warning else TextMuted,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        when (option.status) {
            StreamHostStatus.RESOLVING -> CircularProgressIndicator(
                color = BrandPrimary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )

            StreamHostStatus.FAILED -> Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Coba lagi ${option.link.host.label}",
                tint = Warning,
                modifier = Modifier.size(20.dp),
            )

            StreamHostStatus.READY -> Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Putar dari ${option.link.host.label}",
                tint = BrandPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun StreamWebView(
    url: String,
    onCreated: (WebView) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var created by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            created?.apply {
                loadUrl("about:blank")
                destroy()
            }
            created = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(AndroidColor.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = PlayerWebViewClient(ctx)
                webChromeClient = FullscreenChromeClient(activity)
                tag = url
                loadUrl(url)
                created = this
                onCreated(this)
            }
        },
        update = { view ->
            if (view.tag != url) {
                view.tag = url
                view.loadUrl(url)
            }
        },
    )
}

/** Keeps in-page navigation, hands odd schemes (`intent://`, `market://`) to Android. */
private class PlayerWebViewClient(private val context: Context) : WebViewClient() {

    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: android.webkit.WebResourceRequest,
    ): Boolean {
        val target = request.url.toString()
        if (target.startsWith("http://", true) || target.startsWith("https://", true)) {
            return false
        }
        openInBrowser(context, target)
        return true
    }
}

/**
 * The embed hosts play fullscreen video through [WebChromeClient.onShowCustomView].
 * The view is attached to the window decor, which is what lets the video cover the
 * app bars without fighting Compose layout.
 */
private class FullscreenChromeClient(private val activity: Activity?) : WebChromeClient() {

    private var fullscreenView: View? = null
    private var callback: CustomViewCallback? = null

    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
        val decor = activity?.window?.decorView as? ViewGroup
        if (decor == null || fullscreenView != null) {
            callback.onCustomViewHidden()
            return
        }
        fullscreenView = view
        this.callback = callback
        decor.addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    override fun onHideCustomView() {
        val decor = activity?.window?.decorView as? ViewGroup
        fullscreenView?.let { decor?.removeView(it) }
        fullscreenView = null
        callback?.onCustomViewHidden()
        callback = null
    }
}

private fun openInBrowser(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    else -> (this as? ContextWrapper)?.baseContext?.findActivity()
}
