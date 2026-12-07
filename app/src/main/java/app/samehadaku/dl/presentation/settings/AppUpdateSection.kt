package app.samehadaku.dl.presentation.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.samehadaku.dl.BuildConfig
import app.samehadaku.dl.presentation.components.CompactActionButton
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Danger
import app.samehadaku.dl.presentation.theme.TextSecondary
import app.samehadaku.dl.presentation.update.UpdateCoordinator

private fun updateStatusLabel(state: UpdateCoordinator.UiState): String = when (state.phase) {
    UpdateCoordinator.Phase.CHECKING -> "Menghubungi server pembaruan…"
    UpdateCoordinator.Phase.AVAILABLE,
    UpdateCoordinator.Phase.DOWNLOADING,
    UpdateCoordinator.Phase.READY,
    -> "Versi ${state.release?.version ?: "baru"} sedang diproses"

    UpdateCoordinator.Phase.ERROR -> state.message ?: "Gagal memeriksa pembaruan."
    UpdateCoordinator.Phase.IDLE ->
        "Terpasang v${BuildConfig.VERSION_NAME} · dicek otomatis di latar belakang"
}

/**
 * Manual update check. It lives on the Tentang screen now, next to the changelog it
 * belongs with, instead of in Pengaturan where it was easy to miss.
 */
@Composable
fun AppUpdateSection(viewModel: SettingsViewModel = hiltViewModel()) {
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val busy = updateState.phase == UpdateCoordinator.Phase.CHECKING ||
        updateState.phase == UpdateCoordinator.Phase.DOWNLOADING
    val actionLabel = when (updateState.phase) {
        UpdateCoordinator.Phase.CHECKING -> "Memeriksa"
        UpdateCoordinator.Phase.DOWNLOADING -> "Mengunduh"
        else -> "Periksa"
    }

    SettingSection(
        title = "Pembaruan aplikasi",
        subtitle = "Rilis resmi GitHub",
        icon = Icons.Rounded.SystemUpdateAlt,
        tint = BrandPrimary,
        badge = "v${BuildConfig.VERSION_NAME}",
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = updateStatusLabel(updateState),
                color = if (updateState.phase == UpdateCoordinator.Phase.ERROR) {
                    Danger
                } else {
                    TextSecondary
                },
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(10.dp))
            CompactActionButton(
                text = actionLabel,
                onClick = viewModel::checkForUpdate,
                icon = Icons.Rounded.SystemUpdateAlt,
                enabled = !busy,
                tint = BrandPrimary,
                filled = true,
            )
        }
    }
}
