package com.example.quranoffline

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// Pure UI, no Android classes: the same file is compiled by the app and by the desktop preview that renders it to an image.
/** Colours of the setup screen (the app's dark green). The status and navigation bars use the same two ends of the gradient. */
object SetupColors {
    val top = Color(0xFF14382F)
    val bottom = Color(0xFF0B241E)
    val glow = Color(0xFF3F8F76)
    val gold = Color(0xFFD5A54A)
    val titleText = Color(0xFFFFFFFF)
    val subtitleText = Color(0xFFBCD9CD)
    val statusText = Color(0xFFD3E6DD)
    val creditText = Color(0x99FFFFFF)
}

/** Shown under the bar on the first-run screen: once only, at most 20 seconds (FirstOpenSetup.HARD_MAX_MS), while the app is prepared. */
const val ONCE_ONLY_LINE = "شاشة تُعرض مرة واحدة فقط، وتستغرق حتى ٢٠ ثانية لتجهيز التطبيق."

private val Decelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f) // Material "emphasized decelerate"

/** Arabic-Indic digits, e.g. 35 -> ٣٥. */
fun arabicDigits(n: Int): String = n.toString().map { '٠' + (it - '0') }.joinToString("")

/**
 * The screen itself, free of app state so it can be rendered on its own: [fraction] is the real progress (0..1), [reciterLine] credits the reciter of the streamed ayah.
 * Fill direction follows the layout direction: the screen is RTL, so the bar fills from the right.
 * No bounce anywhere: fade plus a short rise with Material easing. [iconFades] is false on Android 12+, where the system splash already shows the icon.
 */
@Composable
fun SetupScreenContent(fraction: Float, reciterLine: String?, iconBg: androidx.compose.ui.graphics.painter.Painter, iconFg: androidx.compose.ui.graphics.painter.Painter, iconFades: Boolean) {
    val iconIn = remember { Animatable(if (iconFades) 0f else 1f) }
    val barIn = remember { Animatable(0f) }
    val creditIn = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (iconFades) iconIn.animateTo(1f, tween(500, easing = Decelerate)) }
    LaunchedEffect(Unit) { delay(750); barIn.animateTo(1f, tween(400, easing = FastOutSlowInEasing)) }
    LaunchedEffect(Unit) { delay(950); creditIn.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val rise = with(density) { 14.dp.toPx() }
    val pct = (fraction * 100).toInt().coerceIn(0, 100)

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(SetupColors.top, SetupColors.bottom)))) {
        // Soft glow in the screen's own green, centred on the icon, so the icon sits in the composition instead of on it.
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(
            colors = listOf(SetupColors.glow.copy(alpha = 0.30f), SetupColors.glow.copy(alpha = 0.10f), Color.Transparent),
            radius = with(density) { 260.dp.toPx() })))
        // The launcher icon as it looks on the home screen: both adaptive layers (108 dp canvas), seen through a 72 dp window with rounded corners.
        // Scaled so the window is 192 dp, dead centre: exactly where the Android 12 system splash draws its icon, so the hand-over does not move or resize it.
        Box(Modifier.align(Alignment.Center).size(192.dp).graphicsLayer { alpha = iconIn.value; translationY = (1f - iconIn.value) * rise }.clip(RoundedCornerShape(46.dp))) {
            Box(Modifier.requiredSize(318.dp).align(Alignment.Center)) {
                Image(iconBg, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Image(iconFg, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        // No separate title or subtitle: the icon artwork already carries the name and the line, and saying them twice reads as amateur.
        // Progress.
        Column(Modifier.align(Alignment.Center).offset(y = 166.dp).graphicsLayer { alpha = barIn.value }, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(240.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x29FFFFFF)), contentAlignment = Alignment.CenterStart) {
                if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(SetupColors.gold))
            }
            Spacer(Modifier.height(14.dp))
            Text(if (pct > 0) "جارٍ تجهيز التطبيق · ${arabicDigits(pct)}٪" else "جارٍ تجهيز التطبيق", color = SetupColors.statusText, fontSize = 14.sp, maxLines = 1)
            // One calm sentence: this screen is once-only and short. The cap it names is FirstOpenSetup.HARD_MAX_MS (20 s).
            Spacer(Modifier.height(10.dp))
            Text(ONCE_ONLY_LINE, color = SetupColors.subtitleText, fontSize = 12.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.width(300.dp))
        }
        // Credits: small, at the bottom.
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp).graphicsLayer { alpha = creditIn.value }, horizontalAlignment = Alignment.CenterHorizontally) {
            if (reciterLine != null) { Text(reciterLine, color = SetupColors.creditText, fontSize = 11.sp, textAlign = TextAlign.Center); Spacer(Modifier.height(3.dp)) }
            Text("Quran data provided by Quran Foundation", color = SetupColors.creditText, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}

