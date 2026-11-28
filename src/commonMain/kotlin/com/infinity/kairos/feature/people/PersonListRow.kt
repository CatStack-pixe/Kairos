package com.infinity.kairos.feature.people

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ListItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarStorage

@Composable
fun PersonListRow(
    person: Person,
    avatarStorage: AvatarStorage,
    dateLabel: String,
    trailingLabel: String? = null,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        leadingContent = {
            PersonAvatar(person = person, avatarStorage = avatarStorage, size = 42.dp)
        },
        headlineContent = { Text(person.displayName) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(dateLabel)
                person.birthday.let { birthday ->
                    Text(
                        text = "${if (birthday.calendar == CalendarKind.LUNAR) "农历" else "公历"} " +
                            "${birthday.month}月${birthday.day}日",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        trailingContent = trailingLabel?.let {
            {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        it,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
    )
}
