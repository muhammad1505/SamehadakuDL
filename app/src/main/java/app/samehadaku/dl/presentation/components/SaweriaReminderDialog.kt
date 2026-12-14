package app.samehadaku.dl.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.samehadaku.dl.presentation.theme.BrandPink
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary

/**
 * Voluntary support reminder. It is rate-limited by the caller; the dialog
 * itself never starts a payment flow, it only hands the page to the browser.
 */
@Composable
fun SaweriaReminderDialog(
    onOpenSaweria: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            IconDot(
                icon = Icons.Rounded.Favorite,
                size = 40.dp,
                tint = BrandPink,
            )
        },
        title = {
            Text(
                text = "Dukung SaKura?",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = "SaKura gratis dan tanpa iklan. Kalau aplikasi ini membantu, " +
                    "kamu bisa memberi dukungan sukarela lewat Saweria. Tidak ada " +
                    "pembelian di dalam aplikasi; tautan terbuka di browser.",
                color = TextSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onOpenSaweria) {
                Text(
                    text = "Buka Saweria",
                    color = BrandPink,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Nanti", color = TextSecondary)
            }
        },
    )
}
