package app.samehadaku.dl.presentation.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.samehadaku.dl.BuildConfig
import app.samehadaku.dl.R
import app.samehadaku.dl.presentation.components.BrandMark
import app.samehadaku.dl.presentation.theme.Abyss
import app.samehadaku.dl.presentation.theme.BrandAccent
import app.samehadaku.dl.presentation.theme.BrandDisplay
import app.samehadaku.dl.presentation.theme.BrandPrimary
import app.samehadaku.dl.presentation.theme.TextMuted
import app.samehadaku.dl.presentation.theme.TextPrimary
import app.samehadaku.dl.presentation.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    var targetProgress by remember { mutableFloatStateOf(0f) }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "splash-progress",
    )
    // The system splash shows a flat app_background with the brand mark centred.
    // This composable starts on exactly that frame and only then fades the
    // wallpaper and the copy in, so the two splashes read as one animation.
    val backdropAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        label = "splash-backdrop",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(
            durationMillis = 340,
            delayMillis = 170,
            easing = FastOutSlowInEasing,
        ),
        label = "splash-alpha",
    )

    LaunchedEffect(Unit) {
        started = true
        delay(80)
        targetProgress = 0.7f
        delay(470)
        targetProgress = 1f
        delay(210)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Abyss),
    ) {
        Image(
            painter = painterResource(R.drawable.bg_wallpaper),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            // Same crop anchor as AppBackground, so the cosmic art does not
            // visibly shift when the splash crossfades into the home screen.
            alignment = BiasAlignment(horizontalBias = 0.5f, verticalBias = 0.42f),
            alpha = 0.90f * backdropAlpha,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = backdropAlpha }
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Abyss.copy(alpha = 0.42f),
                            Abyss.copy(alpha = 0.64f),
                            Abyss.copy(alpha = 0.94f),
                        ),
                    ),
                ),
        )
        // Extra moon halo behind the logo lockup.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(320.dp)
                .graphicsLayer { alpha = backdropAlpha }
                .background(
                    Brush.radialGradient(
                        listOf(
                            BrandPrimary.copy(alpha = 0.14f),
                            BrandAccent.copy(alpha = 0.07f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // No glow on the first frame: it has to match the flat system
            // splash exactly. The halo below fades in with the wallpaper.
            BrandMark(size = 104.dp, glow = false)
            Spacer(Modifier.height(22.dp))
            Text(
                text = "SaKura",
                color = TextPrimary,
                fontFamily = BrandDisplay,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = contentAlpha },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Anime Downloader & Player",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = contentAlpha },
            )

            Spacer(Modifier.height(38.dp))

            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = contentAlpha },
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(BrandPrimary, Color(0xFFFF6BD6), BrandAccent),
                                ),
                            ),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Memuat aplikasi…",
                        color = TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(progress * 100).roundToInt()}%",
                        color = BrandPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "SaKura  •  v${BuildConfig.VERSION_NAME}",
                color = TextMuted,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.graphicsLayer { alpha = contentAlpha },
            )
        }
    }
}
