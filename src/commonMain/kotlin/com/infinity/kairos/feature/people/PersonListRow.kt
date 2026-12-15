package com.infinity.kairos.feature.people

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.feature.theme.KairosMotion
import com.infinity.kairos.feature.theme.LocalPanelColor
import kotlinx.datetime.LocalDate

@Composable
fun PersonListRow(
    person: Person,
    avatarStorage: AvatarStorage,
    date: LocalDate,
    onClick: () -> Unit,
    daysUntil: Int? = null,
    modifier: Modifier = Modifier,
) {
    ListItem(
        colors = ListItemDefaults.colors(
            containerColor = if (LocalPanelColor.current == Color.Unspecified) {
                MaterialTheme.colorScheme.surface
            } else {
                Color.Transparent
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        leadingContent = {
            PersonAvatar(person = person, avatarStorage = avatarStorage, size = 38.dp)
        },
        headlineContent = { Text(person.displayName) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val birthday = person.birthday
                val lunar = birthday.calendar == CalendarKind.LUNAR
                val month = date.month.ordinal + 1
                Text("${date.year}年${month}月${date.day}日")
                if (lunar || birthday.month != month || birthday.day != date.day) {
                    Text(
                        text = "${if (lunar) "农历" else "公历"} " +
                            "${birthday.month}月${birthday.day}日",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        trailingContent = daysUntil?.let { days ->
            { CountdownBadge(days) }
        },
    )
}

@Composable
private fun CountdownBadge(daysUntil: Int) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (daysUntil) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    Surface(
        modifier = Modifier.clearAndSetSemantics { contentDescription = countdownLabel(daysUntil) },
        shape = CircleShape,
        color = container,
        contentColor = content,
    ) {
        AnimatedContent(
            targetState = daysUntil,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
            transitionSpec = {
                val direction = if (targetState < initialState) 1 else -1
                val enter = fadeIn(tween(KairosMotion.FAST_MILLIS)) +
                    slideInVertically(tween(KairosMotion.STANDARD_MILLIS)) { it * direction / 3 }
                val exit = fadeOut(tween(KairosMotion.PRESS_MILLIS)) +
                    slideOutVertically(tween(KairosMotion.FAST_MILLIS)) { -it * direction / 3 }
                (enter togetherWith exit).using(SizeTransform { _, _ -> tween(KairosMotion.STANDARD_MILLIS) })
            },
            label = "Birthday countdown",
        ) { days ->
            Text(countdownLabel(days), style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun countdownLabel(days: Int): String = when (days) {
    0 -> "今天"
    1 -> "明天"
    else -> "$days 天"
}
