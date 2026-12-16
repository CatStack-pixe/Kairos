package com.infinity.kairos.feature.upcoming

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.infinity.kairos.feature.theme.KairosMotion
import com.infinity.kairos.feature.theme.photoPanel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun UpcomingScreen(
    people: List<Person>,
    avatarStorage: AvatarStorage,
    circles: List<Circle>,
    today: LocalDate,
    selectedCircleId: String?,
    onCircleSelected: (String?) -> Unit,
    onEditPerson: (Person) -> Unit,
    modifier: Modifier = Modifier,
) {
    val birthdays = remember(people, today) {
        people.asSequence()
            .mapNotNull { person ->
                BirthdayCalculator.nextOccurrence(person.birthday, today)?.let { date ->
                    Triple(person, date, today.daysUntil(date))
                }
            }
            .sortedWith(compareBy<Triple<Person, LocalDate, Int>> { it.third }
                .thenBy { it.first.displayName.lowercase() })
            .toList()
    }

    val upcoming = remember(birthdays, selectedCircleId) {
        if (selectedCircleId == null) birthdays else birthdays.filter { selectedCircleId in it.first.circleIds }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Column(Modifier.photoPanel().fillMaxWidth()) {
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
            }
        }

        if (upcoming.isEmpty()) {
            item {
                Text(
                    if (selectedCircleId == null) "还没有生日记录" else "这个圈子暂无生日记录",
                    modifier = Modifier.photoPanel().fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(upcoming, key = { it.first.id }) { (person, date, daysUntil) ->
                PersonListRow(
                    person = person,
                    avatarStorage = avatarStorage,
                    date = date,
                    daysUntil = daysUntil,
                    onClick = { onEditPerson(person) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(KairosMotion.FAST_MILLIS),
                        placementSpec = tween(KairosMotion.SPATIAL_MILLIS),
                        fadeOutSpec = tween(KairosMotion.FAST_MILLIS),
                    ).photoPanel(),
                )
            }
        }
    }
}
