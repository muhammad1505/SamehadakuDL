package app.samehadaku.dl.presentation.update

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.samehadaku.dl.BuildConfig
import app.samehadaku.dl.presentation.components.CompactActionButton
import app.samehadaku.dl.presentation.components.GlassCard
import app.samehadaku.dl.presentation.components.IconDot
import app.samehadaku.dl.presentation.components.StatusPill
import app.samehadaku.dl.presentation.theme.BrandAccent
import app.samehadaku.dl.presentation.theme.BrandGold
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Danger
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.util.formatBytes

/** Right-aligned pill actions so every phase of the dialog uses the same shapes. */
@Composable
private fun DialogActions(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        content = content,
    )
}

/**
 * Announcement card for a new release. The release page opens in a browser so
 * the user downloads the APK and confirms installation outside this app.
 */
@Composable
fun UpdateDialog(
    state: UpdateCoordinator.UiState,
    onRemindLater: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!state.visible) return
    val context = LocalContext.current
    var openError by remember(state.phase, state.release) { mutableStateOf<String?>(null) }

    fun openRelease() {
        val releaseUrl = state.release?.releaseUrl
        val uri = releaseUrl?.let { Uri.parse(it) }
        if (uri == null || uri.scheme != "https" || uri.host != "github.com") {
            openError = "Tautan rilis GitHub tidak valid."
            return
        }
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            .onSuccess { onDismiss() }
            .onFailure { openError = "Browser tidak bisa membuka halaman rilis." }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(18.dp),
            glow = true,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconDot(
                        icon = Icons.Rounded.SystemUpdateAlt,
                        size = 40.dp,
                        tint = BrandPrimary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = dialogTitle(state),
                            color = TextPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "SaKura",
                            color = TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    StatusPill(text = "v${BuildConfig.VERSION_NAME}", color = BrandGold)
                }

                Spacer(Modifier.height(14.dp))

                ReleaseSummary(state)

                when (state.phase) {
                    UpdateCoordinator.Phase.IDLE, UpdateCoordinator.Phase.CHECKING -> {
                        Text(
                            text = "Memeriksa rilis terbaru…",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = BrandPrimary,
                            trackColor = Color.White.copy(alpha = 0.10f),
                        )
                    }

                    UpdateCoordinator.Phase.AVAILABLE -> {
                        Text(
                            text = "Unduh APK dari halaman GitHub. Pemasangan dilanjutkan " +
                                "oleh Android.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(12.dp))
                        DialogActions {
                            CompactActionButton(
                                text = "Nanti",
                                onClick = onRemindLater,
                                tint = TextSecondary,
                            )
                            CompactActionButton(
                                text = "Buka rilis",
                                onClick = { openRelease() },
                                icon = Icons.Rounded.SystemUpdateAlt,
                                tint = BrandPrimary,
                                filled = true,
                            )
                        }
                    }

                    UpdateCoordinator.Phase.ERROR -> {
                        Text(
                            text = state.message ?: "Terjadi kesalahan saat memeriksa pembaruan.",
                            color = Danger,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(12.dp))
                        DialogActions {
                            CompactActionButton(
                                text = "Tutup",
                                onClick = onDismiss,
                                tint = TextSecondary,
                            )
                            CompactActionButton(
                                text = if (state.release != null) "Coba lagi" else "Periksa lagi",
                                onClick = onRetry,
                                icon = Icons.Rounded.SystemUpdateAlt,
                                tint = BrandPrimary,
                                filled = true,
                            )
                        }
                    }
                }
                openError?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        color = Danger,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

private fun dialogTitle(state: UpdateCoordinator.UiState): String = when {
    state.release != null -> "Pembaruan tersedia"
    state.phase == UpdateCoordinator.Phase.ERROR -> "Pembaruan"
    state.phase == UpdateCoordinator.Phase.CHECKING -> "Memeriksa pembaruan"
    else -> "Pembaruan"
}

@Composable
private fun ReleaseSummary(state: UpdateCoordinator.UiState) {
    val release = state.release ?: return
    Text(
        text = "Versi ${release.version} sudah dirilis",
        color = BrandAccent,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(8.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 200.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        release.notes.forEach { note ->
            Row(modifier = Modifier.padding(end = 4.dp)) {
                Text("•", color = BrandPrimary, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = note,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 7.dp),
                )
            }
        }
    }
    if (release.apkSize > 0L) {
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Ukuran unduhan ${formatBytes(release.apkSize)}",
            color = TextMuted,
            style = MaterialTheme.typography.labelSmall,
        )
    }
    Spacer(Modifier.height(14.dp))
}
