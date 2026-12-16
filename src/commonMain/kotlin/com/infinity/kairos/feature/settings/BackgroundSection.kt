package com.infinity.kairos.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.infinity.kairos.data.prepareBackground
import com.infinity.kairos.domain.model.AppearanceSettings
import com.infinity.kairos.domain.model.BackgroundSettings
import com.infinity.kairos.feature.theme.BackgroundImage
import com.infinity.kairos.feature.theme.LocalPhotoPanelBackdrop
import com.infinity.kairos.feature.theme.PhotoPanelBackdrop
import com.infinity.kairos.feature.theme.photoBackdrop
import com.infinity.kairos.feature.theme.photoColorFilter
import com.infinity.kairos.feature.theme.softenedImage
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun BackgroundSection(
    appearance: AppearanceSettings,
    image: ImageBitmap?,
    photoColors: List<Color>?,
    onReplace: suspend (ByteArray?) -> Unit,
    onChange: (BackgroundSettings) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val hasImage = appearance.backgroundPath != null
    var editing by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun update(load: suspend () -> ByteArray?) {
        if (busy) return
        busy = true
        error = ""
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.Default) { load() }
                onReplace(bytes)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "无法更新背景，请检查存储空间或选择 32 MB 以内的图片"
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberFilePickerLauncher(type = FileKitType.Image) { file ->
        if (file != null) {
            update { prepareBackground(file) }
        }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = "调整背景效果",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = !busy) { editing = true },
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("全屏背景", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (hasImage) "卡片模糊 ${appearance.background.panelBlur} · 透明 ${100 - appearance.background.panelOpacity}%"
                    else "选择照片，让控件跟随图片配色",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (hasImage) {
                Switch(
                    checked = appearance.background.enabled,
                    onCheckedChange = { onChange(appearance.background.copy(enabled = it)) },
                    enabled = !busy,
                    modifier = Modifier.semantics { contentDescription = "显示背景图片" },
                )
            } else {
                Button(onClick = { picker.launch() }, enabled = !busy) {
                    Text(if (busy) "处理中…" else "选图")
                }
            }
        }
        if (hasImage) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { editing = true }, enabled = !busy && image != null) { Text("调整效果") }
                TextButton(onClick = { picker.launch() }, enabled = !busy) {
                    Text(if (busy) "处理中…" else "更换图片")
                }
                TextButton(onClick = { removing = true }, enabled = !busy) { Text("移除") }
            }
        }
        if (photoColors != null && appearance.background.enabled) {
            Row(
                modifier = Modifier.padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("从图片取色", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                photoColors.forEach { color ->
                    Box(Modifier.size(18.dp).background(color, CircleShape))
                }
                Switch(
                    checked = appearance.background.matchColors,
                    onCheckedChange = { onChange(appearance.background.copy(matchColors = it)) },
                    modifier = Modifier.semantics { contentDescription = "控件跟随图片配色" },
                )
            }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    }
    if (editing && image != null) {
        BackgroundEditor(
            image = image,
            settings = appearance.background,
            onDismiss = { editing = false },
            onApply = {
                onChange(it.copy(enabled = true))
                editing = false
            },
        )
    }
    if (removing) {
        AlertDialog(
            onDismissRequest = { removing = false },
            title = { Text("移除背景图片？") },
            text = { Text("只移除 Kairos 中的副本，相册原图不受影响。") },
            confirmButton = {
                TextButton(onClick = {
                    removing = false
                    update { null }
                }) { Text("移除") }
            },
            dismissButton = { TextButton(onClick = { removing = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun BackgroundEditor(
    image: ImageBitmap,
    settings: BackgroundSettings,
    onDismiss: () -> Unit,
    onApply: (BackgroundSettings) -> Unit,
) {
    var draft by remember(settings) { mutableStateOf(settings) }
    var selected by remember { mutableStateOf(0) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var viewportOrigin by remember { mutableStateOf(Offset.Zero) }
    val colors = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val previewBackdrop = PhotoPanelBackdrop(
        image = softenedImage(image, draft.panelBlur),
        sourceSize = IntSize(image.width, image.height),
        viewportSize = viewportSize,
        viewportOrigin = viewportOrigin,
        tint = colors.surfaceContainerLow,
        colorFilter = photoColorFilter(draft),
        opacity = draft.panelOpacity / 100f,
        blurStrength = draft.panelBlur,
        zoom = draft.zoom,
        horizontal = draft.horizontal,
        vertical = draft.vertical,
        layoutDirection = layoutDirection,
    )
    val controls = listOf(
        Effect("卡片模糊", draft.panelBlur, 0..48, "") { draft = draft.copy(panelBlur = it) },
        Effect("卡片不透明度", draft.panelOpacity, 0..100) { draft = draft.copy(panelOpacity = it) },
        Effect("明暗", draft.brightness, -100..100) { draft = draft.copy(brightness = it) },
        Effect("饱和度", draft.saturation, 0..200) { draft = draft.copy(saturation = it) },
        Effect("缩放", draft.zoom, 50..300) { draft = draft.copy(zoom = it) },
        Effect("水平", draft.horizontal, -100..100) { draft = draft.copy(horizontal = it) },
        Effect("垂直", draft.vertical, -100..100) { draft = draft.copy(vertical = it) },
    )
    val active = controls[selected]
    CompositionLocalProvider(LocalPhotoPanelBackdrop provides previewBackdrop) {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
          Box(
              Modifier.fillMaxSize().background(colors.background).onGloballyPositioned {
                  viewportSize = it.size
                  viewportOrigin = it.positionInRoot()
              },
          ) {
              BackgroundImage(image, draft, Modifier.fillMaxSize())
              Column(
                  modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp),
                  verticalArrangement = Arrangement.SpaceBetween,
              ) {
                  Surface(
                      shape = MaterialTheme.shapes.large,
                      color = Color.Transparent,
                      contentColor = colors.onSurface,
                      modifier = Modifier.clip(MaterialTheme.shapes.large).photoBackdrop(),
                  ) {
                      Row(
                          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                          TextButton(onClick = onDismiss) { Text("取消") }
                          Text("背景预览", style = MaterialTheme.typography.titleMedium)
                          Button(onClick = { onApply(draft) }) { Text("应用") }
                      }
                  }
                  Surface(
                      color = Color.Transparent,
                      contentColor = colors.onSurface,
                      shape = MaterialTheme.shapes.extraLarge,
                      modifier = Modifier.clip(MaterialTheme.shapes.extraLarge).photoBackdrop(),
                  ) {
                      Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp)) {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                              Text(active.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                              Text("${active.value}${active.unit}", color = colors.primary)
                              TextButton(
                                  onClick = { draft = BackgroundSettings(matchColors = settings.matchColors) },
                              ) { Text("重置") }
                          }
                          Slider(
                              value = active.value.toFloat(),
                              valueRange = active.range.first.toFloat()..active.range.last.toFloat(),
                              onValueChange = { active.update(it.roundToInt()) },
                              modifier = Modifier.semantics { contentDescription = active.name },
                          )
                          controls.chunked(4).forEachIndexed { row, options ->
                              Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                  options.forEachIndexed { col, effect ->
                                      val index = row * 4 + col
                                      Surface(
                                          selected = index == selected,
                                          onClick = { selected = index },
                                          shape = MaterialTheme.shapes.medium,
                                          color = if (index == selected) colors.primaryContainer else Color.Transparent,
                                          contentColor = if (index == selected) colors.onPrimaryContainer else colors.onSurface,
                                          modifier = Modifier.weight(1f),
                                      ) {
                                          Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                              Text(effect.name, style = MaterialTheme.typography.labelMedium)
                                          }
                                      }
                                  }
                              }
                          }
                      }
                  }
              }
          }
        }
    }
}

private class Effect(
    val name: String,
    val value: Int,
    val range: IntRange,
    val unit: String = "%",
    val title: String = name,
    val update: (Int) -> Unit,
)
