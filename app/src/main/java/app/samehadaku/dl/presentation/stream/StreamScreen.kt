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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import app.samehadaku.dl.presentation.components.EmptyState
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.player.DecoderMode
import app.samehadaku.dl.presentation.player.PlayerPreferences
import app.samehadaku.dl.presentation.player.buildPlayer
import app.samehadaku.dl.presentation.theme.BrandPrimary

/**
 * Watches an episode online.
 *
 * The download hosts (Pixeldrain, kDrive, Google Drive, Dropbox, ...) hold the actual
 * video file, so the screen resolves one of them to a direct URL and plays it with the
 * native player. Only when no host can be resolved does it fall back to the site's
 * embed iframe in a WebView, and the full episode page is never loaded in the app.
 */
@Composable
fun StreamScreen(
    onBack: () -> Unit,
    viewModel: StreamViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val current = webView
        if (current != null && current.canGoBack()) current.goBack() else onBack()
    }

    ScreenScaffold(
        topBar = {
            ScreenTopBar(
                title = "Tonton Streaming",
                subtitle = viewModel.subtitle,
                onBack = onBack,
                actions = {
                    val source = state.source
                    if (source != null) {
                        if (source.directUrl == null) {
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
                    title = "Player tidak tersedia",
                    message = state.error ?: "Halaman episode tidak bisa dibaca.",
                    actionLabel = "Coba lagi",
                    onAction = viewModel::load,
                )

                source.directUrl != null -> NativeStreamPlayer(
                    url = source.directUrl,
                    headers = source.directHeaders,
                    modifier = Modifier.fillMaxSize(),
                )

                source.embedded -> StreamWebView(
                    url = source.playUrl,
                    onCreated = { webView = it },
                    modifier = Modifier.fillMaxSize(),
                )

                else -> EmptyState(
                    modifier = Modifier.align(Alignment.Center),
                    icon = Icons.Rounded.Language,
                    title = "Server tidak bisa diputar di aplikasi",
                    message = "Episode ini tidak punya server yang bisa diputar langsung. " +
                        "Buka halamannya di browser untuk menonton.",
                    actionLabel = "Buka di browser",
                    onAction = { openInBrowser(context, source.pageUrl) },
                )
            }
        }
    }
}

/**
 * Plays the resolved file URL. Hosts that check the request origin (Google Drive,
 * MediaFire, Gofile) need their headers on every request, so the media source uses
 * the resolver's header map instead of a bare [MediaItem.fromUri].
 */
@OptIn(UnstableApi::class)
@Composable
private fun NativeStreamPlayer(
    url: String,
    headers: Map<String, String>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val decoderMode = remember(context) {
        DecoderMode.from(PlayerPreferences(context).decoderMode)
    }
    val player: ExoPlayer = remember(decoderMode) { buildPlayer(context, decoderMode) }

    DisposableEffect(player) {
        onDispose {
            player.stop()
            player.release()
        }
    }

    // Streaming from a host is a network source (unlike downloaded files), so the
    // screen pauses it when the app goes to the background instead of keeping the
    // audio running without a notification.
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(player, url, headers) {
        val item = MediaItem.fromUri(url)
        if (headers.isEmpty()) {
            player.setMediaItem(item)
        } else {
            val dataSource = DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(headers)
            player.setMediaSource(
                ProgressiveMediaSource.Factory(dataSource).createMediaSource(item),
            )
        }
        player.prepare()
        player.playWhenReady = true
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val attached = player
            PlayerView(ctx).apply {
                this.player = attached
                setBackgroundColor(AndroidColor.BLACK)
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
        },
        update = { view -> view.player = player },
    )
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
