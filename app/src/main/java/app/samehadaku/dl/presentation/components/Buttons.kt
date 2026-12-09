package app.samehadaku.dl.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.samehadaku.dl.presentation.theme.BrandAccent
import app.samehadaku.dl.presentation.theme.BrandPink
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.Ink
import app.samehadaku.dl.presentation.theme.SlateSurface
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary

private val PrimaryGradient = Brush.linearGradient(
    listOf(
        BrandPrimary,
        Color(0xFFFF6BD6),
        BrandAccent,
    ),
)

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 54.dp,
) {
    val shape = RoundedCornerShape(18.dp)
    val active = enabled && !loading
    Box(
        modifier = modifier
            .pressable(
                enabled = active,
                role = Role.Button,
                pressedScale = 0.975f,
                onClick = onClick,
            )
            .height(height)
            .then(
                if (active) {
                    Modifier.shadow(
                        elevation = 22.dp,
                        shape = shape,
                        ambientColor = BrandPrimary.copy(alpha = 0.60f),
                        spotColor = BrandAccent.copy(alpha = 0.50f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(
                if (active) {
                    PrimaryGradient
                } else {
                    Brush.linearGradient(
                        listOf(
                            BrandPrimary.copy(alpha = 0.30f),
                            Color(0xFFFF6BD6).copy(alpha = 0.30f),
                            BrandAccent.copy(alpha = 0.30f),
                        ),
                    )
                },
            )
            .border(
                width = 1.dp,
                color = if (active) Color.White.copy(alpha = 0.38f) else Color.White.copy(alpha = 0.06f),
                shape = shape,
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
                Spacer(Modifier.width(10.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) Color.White else TextMuted,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(9.dp))
            }
            Text(
                text = text,
                color = if (active) Color.White else Color.White.copy(alpha = 0.45f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 50.dp,
    tint: Color = TextPrimary,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .pressable(
                enabled = enabled,
                role = Role.Button,
                pressedScale = 0.975f,
                onClick = onClick,
            )
            .height(height)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.09f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) tint else TextMuted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = if (enabled) tint else TextMuted,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * One pill shape for every update action: the settings entry and all dialog
 * buttons share it so the updater never shows three different button styles.
 */
@Composable
fun CompactActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    tint: Color = TextPrimary,
    filled: Boolean = false,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .pressable(
                enabled = enabled,
                role = Role.Button,
                pressedScale = 0.97f,
                onClick = onClick,
            )
            .height(36.dp)
            .clip(shape)
            .background(
                if (filled) tint.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.09f),
            )
            .border(
                width = 1.dp,
                color = if (filled) tint.copy(alpha = 0.38f) else Color.White.copy(alpha = 0.16f),
                shape = shape,
            )
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) tint else TextMuted,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = text,
            color = if (enabled) tint else TextMuted,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .pressable(enabled = enabled, role = Role.Button, onClick = onClick)
            .height(38.dp)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.horizontalGradient(listOf(BrandPrimary, BrandPink))
                } else {
                    Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.04f)),
                    )
                },
            )
            .border(
                width = 1.dp,
                color = when {
                    !enabled -> Color.White.copy(alpha = 0.06f)
                    selected -> Color.White.copy(alpha = 0.30f)
                    else -> Color.White.copy(alpha = 0.11f)
                },
                shape = shape,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Ink else TextMuted,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = when {
                selected -> Ink
                !enabled -> TextMuted
                else -> TextPrimary
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

data class SegmentTab(
    val label: String,
    val count: Int? = null,
)

@Composable
fun SegmentedTabs(
    tabs: List<SegmentTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            val itemShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .pressable(
                        role = Role.Tab,
                        pressedScale = 0.96f,
                        onClick = { onSelect(index) },
                    )
                    .weight(1f)
                    .clip(itemShape)
                    .background(
                        if (selected) {
                            Brush.horizontalGradient(
                                listOf(
                                    BrandPrimary.copy(alpha = 0.22f),
                                    BrandAccent.copy(alpha = 0.14f),
                                ),
                            )
                        } else {
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        },
                    )
                    .then(
                        if (selected) {
                            Modifier.border(1.dp, BrandPrimary.copy(alpha = 0.35f), itemShape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tab.label,
                    color = if (selected) BrandPrimary else TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
                if (tab.count != null) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "(${tab.count})",
                        color = if (selected) BrandPrimary.copy(alpha = 0.85f) else TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.13f))
            .border(1.dp, color.copy(alpha = 0.32f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(11.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun GradientFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector,
    contentDescription: String,
) {
    Box(
        modifier = modifier
            .pressable(role = Role.Button, pressedScale = 0.92f, onClick = onClick)
            .size(58.dp)
            .shadow(
                elevation = 18.dp,
                shape = CircleShape,
                ambientColor = BrandPrimary.copy(alpha = 0.55f),
                spotColor = BrandAccent.copy(alpha = 0.45f),
            )
            .clip(CircleShape)
            .background(PrimaryGradient)
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Ink,
            modifier = Modifier.size(26.dp),
        )
    }
}
