package com.infinity.kairos.feature.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.infinity.kairos.domain.model.AppearanceSettings
import com.infinity.kairos.domain.model.ThemeMode
import com.infinity.kairos.domain.model.ThemePreset

private val kairosTypography = Typography().run {
    copy(
        headlineSmall = headlineSmall.copy(fontSize = 18.sp, lineHeight = 24.sp),
        titleLarge = titleLarge.copy(fontSize = 17.sp, lineHeight = 23.sp),
        titleMedium = titleMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = bodyLarge.copy(fontSize = 14.sp, lineHeight = 20.sp),
        bodyMedium = bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = labelLarge.copy(fontSize = 13.sp, lineHeight = 18.sp),
        labelSmall = labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
    )
}

@Composable
internal fun KairosTheme(
    settings: AppearanceSettings,
    wallpaper: Wallpaper?,
    content: @Composable () -> Unit,
) {
    val dark = when (settings.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val visible = wallpaper?.takeIf { settings.background.enabled }
    val palette = visible?.colors?.takeIf { settings.background.matchColors }
    val colors = remember(settings, dark, palette) { kairosColors(settings, dark, palette) }.animated()
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var viewportOrigin by remember { mutableStateOf(Offset.Zero) }
    val layoutDirection = LocalLayoutDirection.current
    val panel = if (visible != null) {
        colors.surfaceContainerLow.copy(alpha = settings.background.panelOpacity / 100f)
    } else {
        Color.Unspecified
    }
    val panelImage = visible?.let { softenedImage(it.image, settings.background.panelBlur) }
    val photoPanelBackdrop = panelImage?.takeIf { viewportSize.width > 0 && viewportSize.height > 0 }?.let {
        val imageSettings = settings.background
        PhotoPanelBackdrop(
            image = it,
            sourceSize = IntSize(visible.image.width, visible.image.height),
            viewportSize = viewportSize,
            viewportOrigin = viewportOrigin,
            tint = colors.surfaceContainerLow,
            colorFilter = photoColorFilter(imageSettings),
            opacity = settings.background.panelOpacity / 100f,
            blurStrength = imageSettings.panelBlur,
            zoom = settings.background.zoom,
            horizontal = settings.background.horizontal,
            vertical = settings.background.vertical,
            layoutDirection = layoutDirection,
        )
    }
    MaterialTheme(colorScheme = colors, typography = kairosTypography) {
        CompositionLocalProvider(
            LocalPanelColor provides panel,
            LocalPhotoPanelBackdrop provides photoPanelBackdrop,
        ) {
            Box(
                Modifier.fillMaxSize().background(colors.background).onGloballyPositioned {
                    viewportSize = it.size
                    viewportOrigin = it.positionInRoot()
                },
            ) {
                if (visible != null) BackgroundImage(visible.image, settings.background, Modifier.fillMaxSize())
                content()
            }
        }
    }
}

internal fun kairosColors(
    settings: AppearanceSettings,
    dark: Boolean,
    photoColors: List<Color>? = null,
): ColorScheme {
    val (primarySeed, secondarySeed, tertiarySeed) = photoColors ?: presetColors(settings.preset)
    val surface = if (dark) Color(0xFF202321) else Color(0xFFFFFEFC)
    val ink = surface.ink()
    val primary = if (photoColors != null) primarySeed else settings.customPrimaryArgb?.let(::Color) ?: primarySeed
    val secondary = if (photoColors != null) secondarySeed else settings.customAccentArgb?.let(::Color) ?: secondarySeed

    fun Color.tint(amount: Float) = copy(alpha = amount).compositeOver(surface)

    // Custom hex colors can be as pale as the surface itself.
    fun Color.readable(): Color {
        val seed = copy(alpha = 1f)
        val target = if (dark) 7f else if (photoColors != null) 5.6f else 4.5f
        for (step in 0..20) {
            val color = ink.copy(alpha = step / 20f).compositeOver(seed)
            if (color.contrast(surface) >= target) return color
        }
        return ink
    }

    val main = primary.readable()
    val support = secondary.readable()
    val accent = tertiarySeed.readable()
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = main,
        onPrimary = main.foreground(),
        primaryContainer = main.tint(if (dark) 0.27f else 0.17f),
        onPrimaryContainer = ink,
        inversePrimary = if (dark) main.copy(alpha = 0.4f).compositeOver(surface) else main.tint(0.35f),
        secondary = support,
        onSecondary = support.foreground(),
        secondaryContainer = support.tint(if (dark) 0.26f else 0.17f),
        onSecondaryContainer = ink,
        tertiary = accent,
        onTertiary = accent.foreground(),
        tertiaryContainer = accent.tint(if (dark) 0.25f else 0.15f),
        onTertiaryContainer = ink,
        background = if (dark) Color(0xFF171918) else Color(0xFFF8F7F3),
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceTint = main,
        surfaceVariant = if (dark) Color(0xFF2C302E) else Color(0xFFEDECE6),
        onSurfaceVariant = ink.tint(0.76f),
        surfaceContainerLowest = if (dark) Color(0xFF151715) else Color.White,
        surfaceContainerLow = main.tint(0.035f),
        surfaceContainer = main.tint(0.065f),
        surfaceContainerHigh = main.tint(0.095f),
        surfaceContainerHighest = main.tint(0.13f),
        outline = ink.tint(0.55f),
        outlineVariant = ink.tint(0.22f),
    )
}

private fun Color.contrast(other: Color): Float {
    val a = luminance() + 0.05f
    val b = other.luminance() + 0.05f
    return maxOf(a, b) / minOf(a, b)
}

private fun Color.ink(): Color =
    if (foreground() == Color.White) Color(0xFFF1F2ED) else Color(0xFF272722)

private fun Color.foreground(): Color =
    if (contrast(Color.White) >= contrast(Color.Black)) Color.White else Color.Black

@Composable
private fun Color.animated(): Color = animateColorAsState(this, tween(KairosMotion.GENTLE_MILLIS)).value

@Composable
private fun ColorScheme.animated(): ColorScheme {
    val main = primary.animated()
    val support = secondary.animated()
    val accent = tertiary.animated()
    val paper = surface.animated()
    // Switch foreground polarity with the surface instead of fading text through gray.
    val ink = paper.ink()
    return copy(
        primary = main,
        onPrimary = main.foreground(),
        primaryContainer = primaryContainer.animated(),
        onPrimaryContainer = ink,
        secondary = support,
        onSecondary = support.foreground(),
        secondaryContainer = secondaryContainer.animated(),
        onSecondaryContainer = ink,
        tertiary = accent,
        onTertiary = accent.foreground(),
        tertiaryContainer = tertiaryContainer.animated(),
        onTertiaryContainer = ink,
        background = background.animated(),
        onBackground = ink,
        surface = paper,
        onSurface = ink,
        surfaceTint = main,
        surfaceVariant = surfaceVariant.animated(),
        onSurfaceVariant = ink.copy(alpha = 0.76f).compositeOver(paper),
        surfaceContainerLowest = surfaceContainerLowest.animated(),
        surfaceContainerLow = surfaceContainerLow.animated(),
        surfaceContainer = surfaceContainer.animated(),
        surfaceContainerHigh = surfaceContainerHigh.animated(),
        surfaceContainerHighest = surfaceContainerHighest.animated(),
    )
}

internal fun presetColors(preset: ThemePreset): List<Color> = when (preset) {
    ThemePreset.CORAL_MINT -> listOf(Color(0xFFB95F50), Color(0xFF52786C), Color(0xFFC09455))
    ThemePreset.LAVENDER_SAGE -> listOf(Color(0xFF776A8A), Color(0xFF637B68), Color(0xFFB17C67))
    ThemePreset.SKY_APRICOT -> listOf(Color(0xFF557C99), Color(0xFF748169), Color(0xFFBC795F))
}
