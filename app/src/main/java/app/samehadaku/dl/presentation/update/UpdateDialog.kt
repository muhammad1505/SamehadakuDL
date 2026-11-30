package app.samehadaku.dl.presentation.update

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
import androidx.compose.material.icons.rounded.Download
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
import java.io.File

/**
 * Announcement card for a new release: what changed, one button to download,
 * one to be reminded tomorrow. Download and install both happen here, so the
 * user never has to find the release page in a browser.
 */
@Composable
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

@Composable
fun UpdateDialog(
    state: UpdateCoordinator.UiState,
    onDownload: () -> Unit,
    onRemindLater: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!state.visible) return
    val context = LocalContext.current
    // Read on every recomposition: the switch lives in system settings, so the
    // label must follow the grant the user just gave without extra state.
    val canInstall = ApkInstaller.canInstall(context)
    var installError by remember(state.phase) { mutableStateOf<String?>(null) }
    val downloading = state.phase == UpdateCoordinator.Phase.DOWNLOADING

    fun startInstall() {
        val file = state.apkPath?.let { path -> File(path) }
        if (file == null || !file.isFile) {
            installError = "Berkas pembaruan tidak ditemukan. Unduh ulang."
            return
        }
        if (!ApkInstaller.canInstall(context)) {
            // The switch lives in system settings; after allowing it the user
            // returns to this same dialog and the install continues from here.
            ApkInstaller.openPermissionSettings(context)
            return
        }
        ApkInstaller.install(context, file).onFailure {
            installError = "Pemasang tidak bisa dibuka. Coba lagi."
        }
    }

    Dialog(onDismissRequest = { if (!downloading) onDismiss() }) {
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
                            text = "Samehadaku Downloader",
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
                        DialogActions {
                            CompactActionButton(
                                text = "Nanti",
                                onClick = onRemindLater,
                                tint = TextSecondary,
                            )
                            CompactActionButton(
                                text = "Unduh",
                                onClick = onDownload,
                                icon = Icons.Rounded.Download,
                                tint = BrandPrimary,
                                filled = true,
                            )
                        }
                    }

                    UpdateCoordinator.Phase.DOWNLOADING -> DownloadProgress(state)

                    UpdateCoordinator.Phase.READY -> {
                        Text(
                            text = "Unduhan selesai dan berkas sudah diverifikasi. Android " +
                                "akan menampilkan konfirmasi pemasangan.",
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
                                text = if (canInstall) "Pasang" else "Izinkan",
                                onClick = { startInstall() },
                                icon = Icons.Rounded.SystemUpdateAlt,
                                tint = BrandPrimary,
                                filled = true,
                            )
                        }
                        if (!canInstall) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Izinkan \"Instal aplikasi tak dikenal\" untuk " +
                                    "Samehadaku Downloader, lalu kembali ke layar ini.",
                                color = BrandGold,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        installError?.let { message ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = message,
                                color = Danger,
                                style = MaterialTheme.typography.labelSmall,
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

@Composable
private fun DownloadProgress(state: UpdateCoordinator.UiState) {
    val fraction = if (state.totalBytes > 0L) {
        (state.downloadedBytes.toFloat() / state.totalBytes).coerceIn(0f, 1f)
    } else {
        0f
    }
    Text(
        text = "Mengunduh di dalam aplikasi… ${(fraction * 100).toInt()}%",
        color = TextSecondary,
        style = MaterialTheme.typography.bodySmall,
    )
    Spacer(Modifier.height(10.dp))
    LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape),
        color = BrandPrimary,
        trackColor = Color.White.copy(alpha = 0.10f),
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "${formatBytes(state.downloadedBytes)} / ${formatBytes(state.totalBytes)}",
        color = TextMuted,
        style = MaterialTheme.typography.labelSmall,
    )
}
