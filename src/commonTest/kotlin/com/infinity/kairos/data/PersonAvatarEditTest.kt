package com.infinity.kairos.data

import com.infinity.kairos.data.db.SelectAvatarCache
import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.Person
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PersonAvatarEditTest {
    private val original = Person(
        id = "person",
        displayName = "Person",
        birthday = Birthday(CalendarKind.GREGORIAN, 12, 2),
        avatarPath = "old.img",
        qqAvatarNumber = "12345678",
        avatarLastFetchedAtEpochMillis = 1,
    )
    private val refreshed = SelectAvatarCache("new.img", "12345678", 2)

    @Test
    fun clearingBindingKeepsTheRefreshedImage() {
        val result = original.copy(
            qqAvatarNumber = null,
            avatarLastFetchedAtEpochMillis = null,
        ).mergeCurrentAvatar(original, refreshed)

        assertEquals("new.img", result.avatarPath)
        assertNull(result.qqAvatarNumber)
        assertNull(result.avatarLastFetchedAtEpochMillis)
    }

    @Test
    fun selectingAnImageKeepsTheExplicitReplacement() {
        val edited = original.copy(
            avatarPath = "manual.img",
            qqAvatarNumber = null,
            avatarLastFetchedAtEpochMillis = null,
        )

        assertEquals(edited, edited.mergeCurrentAvatar(original, refreshed))
    }
}
