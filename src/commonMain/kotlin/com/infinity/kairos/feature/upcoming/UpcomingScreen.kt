package com.infinity.kairos.feature.upcoming

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.infinity.kairos.calendar.BirthdayCalculator
import com.infinity.kairos.domain.model.Circle
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.feature.people.PersonListRow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn
import kotlin.time.Clock

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun UpcomingScreen(
    people: List<Person>,
    avatarStorage: AvatarStorage,
    circles: List<Circle>,
    selectedCircleId: String?,
    onCircleSelected: (String?) -> Unit,
    onEditPerson: (Person) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val upcoming = remember(people, selectedCircleId, today) {
        people.asSequence()
            .filter { selectedCircleId == null || selectedCircleId in it.circleIds }
            .mapNotNull { person ->
                BirthdayCalculator.nextOccurrence(person.birthday, today)?.let { date ->
                    Triple(person, date, today.daysUntil(date))
                }
            }
            .sortedWith(compareBy<Triple<Person, kotlinx.datetime.LocalDate, Int>> { it.third }
                .thenBy { it.first.displayName.lowercase() })
            .toList()
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "即将到来",
            modifier = Modifier.padding(start = 16.dp, top = 16.dp),
            style = MaterialTheme.typography.titleLarge,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedCircleId == null,
                onClick = { onCircleSelected(null) },
                label = { Text("全部") },
            )
            circles.forEach { circle ->
                FilterChip(
                    selected = selectedCircleId == circle.id,
                    onClick = {
                        onCircleSelected(if (selectedCircleId == circle.id) null else circle.id)
                    },
                    label = { Text(circle.name) },
                )
            }
        }

        if (upcoming.isEmpty()) {
            Text(
                "还没有生日记录",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            upcoming.forEach { (person, date, daysUntil) ->
                PersonListRow(
                    person = person,
                    avatarStorage = avatarStorage,
                    dateLabel = "${date.year} 年 ${date.month.ordinal + 1} 月 ${date.day} 日",
                    trailingLabel = when (daysUntil) {
                        0 -> "今天"
                        1 -> "明天"
                        else -> "${daysUntil} 天"
                    },
                    onClick = { onEditPerson(person) },
                )
            }
        }
    }
}
