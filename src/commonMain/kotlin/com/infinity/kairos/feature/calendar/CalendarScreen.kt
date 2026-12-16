package com.infinity.kairos.feature.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.infinity.kairos.calendar.BirthdayCalculator
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.feature.people.PersonAvatar
import com.infinity.kairos.feature.people.PersonListRow
import com.infinity.kairos.feature.theme.KairosMotion
import com.infinity.kairos.feature.theme.photoPanel
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

@Composable
fun CalendarScreen(
    people: List<Person>,
    avatarStorage: AvatarStorage,
    today: LocalDate,
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    circleId: String?,
    onEditPerson: (Person) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visiblePeople = remember(people, circleId) {
        if (circleId == null) people else people.filter { circleId in it.circleIds }
    }
    val month = selectedDate.yearMonth
    val page = remember(month, visiblePeople) { CalendarMonth(month, visiblePeople) }
    val shiftMonth: (Long) -> Unit = { onDateSelected(selectedDate.plus(it, DateTimeUnit.MONTH)) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 88.dp),
    ) {
        Column(Modifier.photoPanel().fillMaxWidth()) {
            MonthHeader(
                month = month,
                onShift = shiftMonth,
                onToday = { onDateSelected(today) },
            )
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Text(
                        label,
                        modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            MonthGrid(page, selectedDate, today, avatarStorage, shiftMonth, onDateSelected)
        }
        Column(Modifier.photoPanel().fillMaxWidth().padding(bottom = 6.dp)) {
            BirthdayDetails(selectedDate, page.birthdays[selectedDate].orEmpty(), avatarStorage, onEditPerson)
        }
    }
}

@Composable
private fun MonthHeader(
    month: YearMonth,
    onShift: (Long) -> Unit,
    onToday: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Crossfade(
            targetState = month,
            modifier = Modifier.weight(1f),
            animationSpec = tween(KairosMotion.FAST_MILLIS),
            label = "Calendar heading",
        ) { displayed ->
            Text(
                "${displayed.year}年${displayed.month.ordinal + 1}月",
                style = MaterialTheme.typography.titleLarge,
            )
        }
        IconButton(onClick = { onShift(-1) }) {
            Icon(Icons.Default.ChevronLeft, contentDescription = "上个月")
        }
        TextButton(onClick = onToday) { Text("今天") }
        IconButton(onClick = { onShift(1) }) {
            Icon(Icons.Default.ChevronRight, contentDescription = "下个月")
        }
    }
}

@Composable
private fun MonthGrid(
    page: CalendarMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    avatarStorage: AvatarStorage,
    onShift: (Long) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
) {
    val shiftMonth by rememberUpdatedState(onShift)
    val typography = MaterialTheme.typography
    // Reserve six rows at the current text scale so the details stay anchored across months.
    val rowHeight = with(LocalDensity.current) {
        val labelHeight = typography.labelSmall.lineHeight.toDp()
        typography.bodyMedium.lineHeight.toDp() + labelHeight + labelHeight.coerceAtLeast(16.dp) + 8.dp
    }
    AnimatedContent(
        targetState = page,
        contentKey = { it.month },
        label = "Calendar month",
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight * 6)
            .pointerInput(Unit) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        val threshold = size.width * 0.15f
                        when {
                            drag > threshold -> shiftMonth(-1)
                            drag < -threshold -> shiftMonth(1)
                        }
                    },
                    onHorizontalDrag = { _, amount -> drag += amount },
                )
            },
        transitionSpec = {
            val direction = if (targetState.month > initialState.month) 1 else -1
            val enter = slideInHorizontally(tween(KairosMotion.SPATIAL_MILLIS)) { direction * it / 12 }
            val exit = slideOutHorizontally(tween(KairosMotion.FAST_MILLIS)) { -direction * it / 12 }
            (enter + fadeIn(tween(KairosMotion.STANDARD_MILLIS))) togetherWith (exit + fadeOut(tween(KairosMotion.FAST_MILLIS)))
        },
    ) { displayed ->
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
            displayed.weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    week.forEach { date ->
                        if (date == null) {
                            Box(Modifier.weight(1f))
                        } else {
                            CalendarDayCell(
                                date = date,
                                selected = selectedDate == date,
                                today = today == date,
                                enabled = displayed.month == page.month,
                                birthdays = displayed.birthdays[date].orEmpty(),
                                avatarStorage = avatarStorage,
                                onClick = { onDateSelected(date) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BirthdayDetails(
    selectedDate: LocalDate,
    people: List<Person>,
    avatarStorage: AvatarStorage,
    onEditPerson: (Person) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${selectedDate.year} 年 ${selectedDate.month.ordinal + 1} 月 ${selectedDate.day} 日",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
        )
        if (people.isNotEmpty()) {
            Text("${people.size} 位寿星", color = MaterialTheme.colorScheme.secondary)
        }
    }
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
    val offset = with(LocalDensity.current) { 6.dp.roundToPx() }
    AnimatedContent(
        targetState = selectedDate to people,
        label = "Selected birthdays",
        contentKey = { (date, birthdays) -> date.takeIf { birthdays.isNotEmpty() } },
        transitionSpec = {
            val enter = slideInVertically(tween(KairosMotion.STANDARD_MILLIS)) { offset } + fadeIn(tween(KairosMotion.FAST_MILLIS))
            val exit = fadeOut(tween(KairosMotion.PRESS_MILLIS))
            (enter togetherWith exit).using(SizeTransform { _, _ -> tween(KairosMotion.STANDARD_MILLIS) })
        },
    ) { (date, birthdays) ->
        Column(modifier = Modifier.fillMaxWidth()) {
            if (birthdays.isEmpty()) {
                Text(
                    "这一天暂无生日",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            birthdays.forEach { person ->
                key(person.id) {
                    PersonListRow(
                        person = person,
                        avatarStorage = avatarStorage,
                        date = date,
                        onClick = { if (date == selectedDate) onEditPerson(person) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    selected: Boolean,
    today: Boolean,
    enabled: Boolean,
    birthdays: List<Person>,
    avatarStorage: AvatarStorage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lunarLabel = remember(date) { BirthdayCalculator.lunarDayLabel(date).orEmpty() }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, tween(KairosMotion.PRESS_MILLIS))
    val selection by animateFloatAsState(if (selected) 1f else 0f, tween(KairosMotion.FAST_MILLIS))
    val colors = MaterialTheme.colorScheme
    val background = if (birthdays.isEmpty()) colors.primaryContainer.copy(alpha = 0f) else colors.secondaryContainer
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .padding(2.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(lerp(background, colors.primaryContainer, selection))
            .border(1.dp, colors.primary.copy(alpha = selection), shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .semantics { if (today) stateDescription = "今天" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            date.day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = lerp(if (today) colors.primary else colors.onSurface, colors.onPrimaryContainer, selection),
            fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
            textDecoration = if (today) TextDecoration.Underline else TextDecoration.None,
            maxLines = 1,
        )
        Text(
            lunarLabel,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Row(
            modifier = Modifier.height(with(LocalDensity.current) {
                MaterialTheme.typography.labelSmall.lineHeight.toDp().coerceAtLeast(16.dp)
            }),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            birthdays.take(if (birthdays.size > 2) 1 else 2).forEach { person ->
                PersonAvatar(person, avatarStorage, size = 15.dp)
            }
            if (birthdays.size > 2) {
                Text("+${birthdays.size - 1}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}
