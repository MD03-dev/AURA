package com.aura.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.app.data.MotionLevel
import kotlinx.coroutines.delay

/** Global animation level. FULL = all effects, REDUCED = fades only, OFF = no animation (low-end devices). */
val LocalMotion = compositionLocalOf { MotionLevel.FULL }

object MotionTokens {
    const val FAST = 160
    const val MEDIUM = 300
    const val SLOW = 480
}

/** Direction-aware tab transition: slides toward the new tab with a cross-fade. */
fun tabTransition(from: Int, to: Int, level: MotionLevel): ContentTransform {
    if (level == MotionLevel.OFF) return EnterTransition.None togetherWith ExitTransition.None
    if (level == MotionLevel.REDUCED) {
        return fadeIn(tween(MotionTokens.FAST)) togetherWith fadeOut(tween(MotionTokens.FAST))
    }
    val dir = if (to >= from) 1 else -1
    val enter = slideInHorizontally(tween(MotionTokens.MEDIUM, easing = FastOutSlowInEasing)) { full -> full / 5 * dir } +
        fadeIn(tween(MotionTokens.MEDIUM))
    val exit = slideOutHorizontally(tween(MotionTokens.MEDIUM, easing = FastOutSlowInEasing)) { full -> -full / 5 * dir } +
        fadeOut(tween(MotionTokens.FAST))
    return enter togetherWith exit
}

/** Springy press feedback for any clickable surface. */
fun Modifier.pressScale(onClick: () -> Unit): Modifier = composed {
    val level = LocalMotion.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && level != MotionLevel.OFF) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    this.scale(scale).clickable(interactionSource = source, indication = null, onClick = onClick)
}

/** Fades/slides content in once, optionally staggered. Skipped entirely when motion is OFF. */
@Composable
fun Reveal(delayMs: Int = 0, content: @Composable () -> Unit) {
    val level = LocalMotion.current
    if (level == MotionLevel.OFF) {
        content()
        return
    }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (level == MotionLevel.FULL && delayMs > 0) delay(delayMs.toLong())
        shown = true
    }
    val enter: EnterTransition = if (level == MotionLevel.FULL) {
        fadeIn(tween(MotionTokens.MEDIUM)) + slideInVertically(tween(MotionTokens.MEDIUM)) { it / 5 }
    } else {
        fadeIn(tween(MotionTokens.FAST))
    }
    AnimatedVisibility(visible = shown, enter = enter) { content() }
}

@Composable
fun ThinkingDots(color: Color = Accent) {
    val level = LocalMotion.current
    val phase: State<Float> = if (level == MotionLevel.OFF) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "dots").animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
            label = "dotsPhase"
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until 3) {
            val x = ((phase.value - i) + 3f) % 3f
            val a = if (level == MotionLevel.OFF) 0.7f else 0.3f + 0.7f * (1f - x.coerceIn(0f, 1f))
            Box(Modifier.size(6.dp).alpha(a).background(color, CircleShape))
        }
    }
}

@Composable
private fun PulseRing(color: Color, diameter: Dp) {
    val t = rememberInfiniteTransition(label = "ring").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "ringPhase"
    )
    Canvas(Modifier.size(diameter + 16.dp)) {
        val base = diameter.toPx() / 2f
        val p = t.value
        drawCircle(color = color.copy(alpha = 0.45f * (1f - p)), radius = base + 8.dp.toPx() * p)
    }
}

@Composable
fun AgentAvatar(name: String, color: Color, thinking: Boolean, size: Dp = 40.dp) {
    Box(Modifier.size(size + 16.dp), contentAlignment = Alignment.Center) {
        if (thinking && LocalMotion.current == MotionLevel.FULL) PulseRing(color, diameter = size)
        Box(
            Modifier.size(size).background(color.copy(alpha = 0.22f), CircleShape).border(2.dp, color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(name.take(1).uppercase(), color = color, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
        }
    }
}

/** Screen title with a slowly drifting colour glow (static when motion is reduced/off). */
@Composable
fun ZHeader(title: String, subtitle: String) {
    val level = LocalMotion.current
    val shift: State<Float> = if (level == MotionLevel.FULL) {
        rememberInfiniteTransition(label = "glow").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse),
            label = "glowShift"
        )
    } else {
        remember { mutableFloatStateOf(0.5f) }
    }
    Column(
        Modifier.fillMaxWidth()
            .drawBehind {
                val w = size.width
                drawRect(
                    Brush.horizontalGradient(
                        colors = listOf(Accent.copy(alpha = 0.20f), Teal.copy(alpha = 0.10f), Color.Transparent),
                        startX = -w * 0.4f + w * 0.8f * shift.value,
                        endX = w * 0.9f + w * 0.8f * shift.value
                    )
                )
            }
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.size(4.dp))
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}
