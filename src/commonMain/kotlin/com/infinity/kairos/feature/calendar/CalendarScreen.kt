package com.infinity.kairos.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.infinity.kairos.calendar.BirthdayCalculator
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.feature.people.PersonListRow
import com.infinity.kairos.feature.people.PersonAvatar
import kotlinx.datetime.LocalDate

@Composable
fun CalendarScreen(
    people: List<Person>,
    avatarStorage: AvatarStorage,
    initialDate: LocalDate,
    circleId: String?,
    onEditPerson: (Person) -> Unit,
    modifier: Modifier = Modifier,
) {
    var monthStart by remember {
        mutableStateOf(LocalDate(initialDate.year, initialDate.month.ordinal + 1, 1))
    }
    var selectedDate by remember { mutableStateOf(initialDate) }
    val visiblePeople = remember(people, circleId) {
        if (circleId == null) people else people.filter { circleId in it.circleIds }
    }
    val birthdayMap = remember(monthStart, visiblePeople) {
        BirthdayCalculator.occurrencesInMonth(monthStart.year, monthStart.month.ordinal + 1, visiblePeople)
    }
    val firstWeekdayOffset = monthStart.dayOfWeek.ordinal
    val monthDays = daysInMonth(monthStart.year, monthStart.month.ordinal + 1)
    val cellCount = ((firstWeekdayOffset + monthDays + 6) / 7) * 7
    val cells: List<Int?> = List(cellCount) { index ->
        (index - firstWeekdayOffset + 1).takeIf { it in 1..monthDays }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = {
                    monthStart = shiftMonth(monthStart, -1)
                    selectedDate = LocalDate(
                        monthStart.year,
                        monthStart.month.ordinal + 1,
                        selectedDate.day.coerceAtMost(daysInMonth(monthStart.year, monthStart.month.ordinal + 1)),
                    )
                },
            ) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "上个月")
            }
            Text(
                "${monthStart.year} 年 ${monthStart.month.ordinal + 1} 月",
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(
                onClick = {
                    monthStart = shiftMonth(monthStart, 1)
                    selectedDate = LocalDate(
                        monthStart.year,
                        monthStart.month.ordinal + 1,
                        selectedDate.day.coerceAtMost(daysInMonth(monthStart.year, monthStart.month.ordinal + 1)),
                    )
                },
            ) {
                Icon(Icons.Default.ChevronRight, contentDescription = "下个月")
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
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

        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                week.forEach { day ->
                    if (day == null) {
                        Box(Modifier.weight(1f).aspectRatio(0.72f).padding(2.dp))
                    } else {
                        val date = LocalDate(monthStart.year, monthStart.month.ordinal + 1, day)
                        val attendees = birthdayMap[date].orEmpty()
                        CalendarDayCell(
                            date = date,
                            selected = selectedDate == date,
                            birthdays = attendees,
                            avatarStorage = avatarStorage,
                            onClick = { selectedDate = date },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${selectedDate.year} 年 ${selectedDate.month.ordinal + 1} 月 ${selectedDate.day} 日",
                style = MaterialTheme.typography.titleMedium,
            )
            val count = birthdayMap[selectedDate].orEmpty().size
            if (count > 0) {
                Text("$count 位寿星", color = MaterialTheme.colorScheme.secondary)
            }
        }
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        val selectedPeople = birthdayMap[selectedDate].orEmpty()
        if (selectedPeople.isEmpty()) {
            Text(
                "这一天暂无生日",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            selectedPeople.forEach { person ->
                PersonListRow(
                    person = person,
                    avatarStorage = avatarStorage,
                    dateLabel = "${selectedDate.month.ordinal + 1} 月 ${selectedDate.day} 日",
                    onClick = { onEditPerson(person) },
                )
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    selected: Boolean,
    birthdays: List<Person>,
    avatarStorage: AvatarStorage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        birthdays.isNotEmpty() -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
        else -> MaterialTheme.colorScheme.surface
    }
    Column(
        modifier = modifier
            .aspectRatio(0.72f)
            .padding(2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(top = 5.dp, bottom = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            date.day.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        Text(
            BirthdayCalculator.lunarDayLabel(date).orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        if (birthdays.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                birthdays.take(2).forEach { person ->
                    PersonAvatar(person, avatarStorage, size = 15.dp)
                }
                if (birthdays.size > 2) {
                    Text("+${birthdays.size - 2}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private fun shiftMonth(date: LocalDate, amount: Int): LocalDate {
    val absoluteMonth = date.year * 12 + date.month.ordinal + amount
    val year = absoluteMonth / 12
    val month = absoluteMonth - year * 12 + 1
    return LocalDate(year, month, 1)
}

private fun daysInMonth(year: Int, month: Int): Int = when (month) {
    2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
    4, 6, 9, 11 -> 30
    else -> 31
}
