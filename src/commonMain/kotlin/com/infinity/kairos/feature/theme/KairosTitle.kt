package com.infinity.kairos.feature.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun KairosTitle(showConsole: Boolean, today: LocalDate, birthdaysToday: Int) {
    val intro = remember { Animatable(0f) }
    val burst = remember { Animatable(1f) }
    var celebrated by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        intro.animateTo(1f, tween(KairosMotion.GENTLE_MILLIS))
    }
    LaunchedEffect(today, birthdaysToday > 0) {
        if (birthdaysToday > 0 && celebrated != today.toString()) {
            celebrated = today.toString()
            burst.snapTo(0f)
            burst.animateTo(1f, tween(KairosMotion.CELEBRATION_MILLIS, easing = LinearEasing))
        } else {
            burst.snapTo(1f)
        }
    }
    if (showConsole) {
        Text("调试控制台", style = MaterialTheme.typography.titleLarge)
        return
    }

    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.size(21.dp)) {
            val unit = size.width / 24f
            val progress = intro.value
            // The three strokes and two small outlines follow the launcher mark.
            repeat(3) { index ->
                val start = Offset(3f + index * 4, 12f + index * 4) * unit
                val length = (progress * 1.4f - index * 0.2f).coerceIn(0f, 1f)
                drawLine(
                    color = colors.primary,
                    start = start,
                    end = start + Offset(9f, -9f) * (unit * length),
                    strokeWidth = unit * 4,
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(colors.secondary, unit * 1.7f, Offset(3f, 21f) * unit, style = Stroke(unit))
            rotate(45f, Offset(21f, 3f) * unit) {
                drawRect(
                    colors.secondary,
                    topLeft = Offset(19.2f, 1.2f) * unit,
                    size = Size(3.6f, 3.6f) * unit,
                    style = Stroke(unit),
                )
            }
        }
        Text("Kairos", style = MaterialTheme.typography.titleLarge)
        if (birthdaysToday > 0) {
            Text(
                text = "今日 $birthdaysToday 位寿星",
                color = colors.secondary,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
            Canvas(Modifier.size(24.dp)) {
                val t = burst.value
                if (t >= 1f) return@Canvas
                sparkle(center, colors.primary, t, 6f)
                sparkle(center + Offset(10.dp.toPx(), -5.dp.toPx()), colors.tertiary, t - 0.14f, 4f)
                sparkle(center + Offset(8.dp.toPx(), 7.dp.toPx()), colors.secondary, t - 0.27f, 3f)
            }
        }
    }
}

private fun DrawScope.sparkle(origin: Offset, color: Color, elapsed: Float, radius: Float) {
    val phase = (elapsed / 0.73f).coerceIn(0f, 1f)
    if (phase == 0f || phase == 1f) return
    val size = radius.dp.toPx() * sin(phase * PI).toFloat()
    val position = origin - Offset(0f, (phase - 0.5f) * 12.dp.toPx())
    val horizontal = Offset(size * 0.75f, 0f)
    val vertical = Offset(0f, size)
    drawLine(color, position - horizontal, position + horizontal, size * 0.34f, StrokeCap.Round)
    drawLine(color, position - vertical, position + vertical, size * 0.34f, StrokeCap.Round)
}
