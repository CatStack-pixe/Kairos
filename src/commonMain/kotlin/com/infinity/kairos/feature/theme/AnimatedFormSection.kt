package com.infinity.kairos.feature.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

@Composable
internal fun AnimatedFormSection(
    visible: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(KairosMotion.STANDARD_MILLIS), expandFrom = Alignment.Top) +
            fadeIn(tween(KairosMotion.FAST_MILLIS)),
        exit = shrinkVertically(tween(KairosMotion.FAST_MILLIS), shrinkTowards = Alignment.Top) +
            fadeOut(tween(KairosMotion.PRESS_MILLIS)),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}
