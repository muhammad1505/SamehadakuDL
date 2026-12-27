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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import app.samehadaku.dl.presentation.components.EmptyState
import app.samehadaku.dl.presentation.components.GlassButton
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.GlassIconButton
import app.samehadaku.dl.presentation.components.ScreenScaffold
import app.samehadaku.dl.presentation.components.ScreenTopBar
import app.samehadaku.dl.presentation.theme.BrandMint
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary

/**
 * Fallback player: the site's own embed in a WebView.
 *
 * Host and resolution are picked inside the internal player, so this screen is only
 * opened from there (or from the browser button) when no download host can play.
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
        if (state.showEmbed) {
            val current = webView
            if (current != null && current.canGoBack()) current.goBack() else onBack()
        } else {
            onBack()
        }
    }

    ScreenScaffold(
        topBar = {
            ScreenTopBar(
                title = "Player situs",
                subtitle = viewModel.subtitle,
                onBack = onBack,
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
                    title = "Player situs tidak tersedia",
                    message = state.error ?: "Halaman episode tidak bisa dibaca.",
                    actionLabel = "Coba lagi",
                    onAction = viewModel::load,
                )

                else -> EmbedUnavailable(
                    message = state.error ?: "Episode ini tidak punya player situs.",
                    onBrowser = { openInBrowser(context, source.pageUrl) },
                )
            }
        }
    }
}

@Composable
private fun EmbedUnavailable(
    message: String,
    onBrowser: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Pakai browser",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = message,
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        GlassButton(
            text = "Buka di browser",
            onClick = onBrowser,
            icon = Icons.Rounded.Language,
            modifier = Modifier.fillMaxWidth(),
            height = 46.dp,
            tint = BrandMint,
        )
        Text(
            text = "Server unduhan tetap bisa dipilih dari pemutar saat episodenya diputar.",
            color = TextSecondary,
            style = MaterialTheme.typography.labelSmall,
        )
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

/**
 * Keeps in-page navigation on the streaming page itself. Custom schemes
 * (`intent://`, `market://`, ...) are common ad redirects, so they are blocked
 * instead of launching another app behind the user's back.
 */
private class PlayerWebViewClient(private val context: Context) : WebViewClient() {

    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: android.webkit.WebResourceRequest,
    ): Boolean {
        val scheme = request.url.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") return false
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
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
    val scheme = uri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return
    val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    else -> (this as? ContextWrapper)?.baseContext?.findActivity()
}
