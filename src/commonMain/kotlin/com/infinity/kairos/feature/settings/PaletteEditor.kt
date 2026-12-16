package com.infinity.kairos.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.infinity.kairos.domain.model.AppearanceSettings
import com.infinity.kairos.feature.theme.presetColors
import kotlin.math.roundToInt

private enum class PaletteSlot(val label: String) {
    PRIMARY("主色"),
    ACCENT("辅助色"),
}

@Composable
internal fun PaletteEditor(
    appearance: AppearanceSettings,
    onApply: (AppearanceSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = presetColors(appearance.preset)
    var editing by remember(appearance.preset) { mutableStateOf<PaletteSlot?>(null) }
    val primary = appearance.customPrimaryArgb?.let(::Color) ?: colors[0]
    val accent = appearance.customAccentArgb?.let(::Color) ?: colors[1]

    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PaletteSlot.entries.forEach { slot ->
            val color = if (slot == PaletteSlot.PRIMARY) primary else accent
            Surface(
                onClick = { editing = slot },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ColorSwatch(color)
                    Column {
                        Text(slot.label, style = MaterialTheme.typography.labelLarge)
                        Text(
                            color.hex(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }

    editing?.let { slot ->
        PaletteDialog(
            title = slot.label,
            initial = if (slot == PaletteSlot.PRIMARY) primary else accent,
            onDismiss = { editing = null },
            onApply = { value ->
                editing = null
                val updated = when (slot) {
                    PaletteSlot.PRIMARY -> appearance.copy(customPrimaryArgb = value)
                    PaletteSlot.ACCENT -> appearance.copy(customAccentArgb = value)
                }
                if (updated != appearance) onApply(updated)
            },
        )
    }
}

@Composable
private fun ColorSwatch(color: Color) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .background(color, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
}

@Composable
private fun PaletteDialog(
    title: String,
    initial: Color,
    onDismiss: () -> Unit,
    onApply: (Long?) -> Unit,
) {
    var hsv by remember(initial) { mutableStateOf(PaletteColor.from(initial)) }
    var hex by remember(initial) { mutableStateOf(initial.hex()) }
    val parsed = parsePaletteHex(hex)

    fun select(value: PaletteColor) {
        hsv = value
        hex = value.color.hex()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("调整$title") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .semantics { contentDescription = "横向调整饱和度，纵向调整明度" }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                var change = awaitFirstDown()
                                while (change.pressed) {
                                    change.consume()
                                    select(hsv.copy(
                                        saturation = (change.position.x / size.width).coerceIn(0f, 1f),
                                        value = 1f - (change.position.y / size.height).coerceIn(0f, 1f),
                                    ))
                                    change = awaitPointerEvent().changes.firstOrNull { it.id == change.id }
                                        ?: break
                                }
                            }
                        },
                ) {
                    val hue = Color.hsv(hsv.hue, 1f, 1f)
                    drawRect(Brush.horizontalGradient(listOf(Color.White, hue)))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val cursor = Offset(hsv.saturation * size.width, (1f - hsv.value) * size.height)
                    drawCircle(Color.Black, 8.dp.toPx(), cursor, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.White, 8.dp.toPx(), cursor, style = Stroke(2.dp.toPx()))
                }
                Text(
                    "饱和度 ${(hsv.saturation * 100).roundToInt()}%    明度 ${(hsv.value * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                )
                Box(contentAlignment = Alignment.Center) {
                    val rainbow = remember { Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f, 1f, 1f) }) }
                    Box(Modifier.fillMaxWidth().height(12.dp).background(rainbow, CircleShape))
                    Slider(
                        value = hsv.hue,
                        onValueChange = { select(hsv.copy(hue = it)) },
                        valueRange = 0f..360f,
                        modifier = Modifier.semantics { contentDescription = "色相" },
                        colors = SliderDefaults.colors(
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent,
                        ),
                    )
                }
                OutlinedTextField(
                    value = hex,
                    onValueChange = { input ->
                        hex = input
                        parsePaletteHex(input)?.let { hsv = PaletteColor.from(Color(it)) }
                    },
                    label = { Text("HEX 色值") },
                    placeholder = { Text("#RRGGBB") },
                    leadingIcon = { ColorSwatch(hsv.color) },
                    singleLine = true,
                    isError = parsed == null,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (parsed == null) {
                    Text("请输入六位十六进制色值", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = { onApply(null) }) { Text("恢复预设$title") }
            }
        },
        confirmButton = {
            TextButton(enabled = parsed != null, onClick = { if (parsed != null) onApply(parsed) }) {
                Text("应用")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

internal data class PaletteColor(val hue: Float, val saturation: Float, val value: Float) {
    val color: Color get() = Color.hsv(hue, saturation, value)

    companion object {
        fun from(color: Color): PaletteColor {
            val r = color.red
            val g = color.green
            val b = color.blue
            val max = maxOf(r, g, b)
            val range = max - minOf(r, g, b)
            if (range == 0f) return PaletteColor(0f, 0f, max)
            val sector = when (max) {
                r -> (g - b) / range
                g -> (b - r) / range + 2f
                else -> (r - g) / range + 4f
            }
            return PaletteColor((sector * 60f + 360f) % 360f, range / max, max)
        }
    }
}

private fun Color.hex(): String =
    "#" + (toArgb() and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()

internal fun parsePaletteHex(input: String): Long? {
    val digits = input.trim().removePrefix("#")
    if (digits.length != 6 || digits.any { it !in "0123456789abcdefABCDEF" }) return null
    return 0xFF000000 or digits.toLong(16)
}
