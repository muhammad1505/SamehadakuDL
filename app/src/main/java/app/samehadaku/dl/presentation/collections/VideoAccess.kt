package app.samehadaku.dl.presentation.collections

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.samehadaku.dl.presentation.components.GlassButton
import app.samehadaku.dl.presentation.theme.TextSecondary

/** PARTIAL is Android 14's "select photos and videos" choice. */
internal enum class VideoAccess { FULL, PARTIAL, NONE }

internal fun videoAccessOf(sdk: Int, full: Boolean, selected: Boolean): VideoAccess = when {
    full -> VideoAccess.FULL
    sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && selected -> VideoAccess.PARTIAL
    else -> VideoAccess.NONE
}

internal fun videoAccess(context: Context, permission: String): VideoAccess {
    fun granted(name: String) =
        ContextCompat.checkSelfPermission(context, name) == PackageManager.PERMISSION_GRANTED
    val selected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    return videoAccessOf(Build.VERSION.SDK_INT, granted(permission), selected)
}

/** Android 14 needs both asked together to offer, and later change, a selection. */
internal fun permissionsToRequest(permission: String): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        arrayOf(permission, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    } else {
        arrayOf(permission)
    }

@Composable
internal fun PartialAccessNotice(onChange: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Hanya video yang dipilih yang terbaca, jadi sebagian episode lama " +
                "bisa tidak muncul.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        GlassButton(text = "Ubah izin video", onClick = onChange, height = 40.dp)
    }
}
