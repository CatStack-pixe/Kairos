package com.infinity.kairos.data

import com.infinity.kairos.domain.model.AppPreferences
import com.infinity.kairos.domain.model.BackgroundSettings
import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.KairosBackup
import com.infinity.kairos.domain.model.Person
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KairosBackupTest {
    @Test
    fun versionedBackupRoundTripsWithPeopleAndAvatarBytes() {
        val backup = KairosBackup(
            people = listOf(
                Person(
                    id = "person-1",
                    displayName = "Kairos",
                    birthday = Birthday(CalendarKind.GREGORIAN, month = 11, day = 29),
                    qqAvatarNumber = "12345678",
                    avatarLastFetchedAtEpochMillis = 1_800_000_000_000L,
                ),
            ),
            circles = emptyList(),
            preferences = AppPreferences(),
            avatarBase64ByPersonId = mapOf("person-1" to "aGVsbG8="),
        )

        assertEquals(backup, Json.decodeFromString(Json.encodeToString(backup)))
    }

    @Test
    fun backupWithoutQqAvatarFieldsRemainsCompatible() {
        val restored = Json.decodeFromString<Person>(
            """{"id":"person-1","displayName":"Kairos","birthday":{"calendar":"GREGORIAN","month":11,"day":29}}""",
        )

        assertEquals(null, restored.qqAvatarNumber)
        assertEquals(null, restored.avatarLastFetchedAtEpochMillis)
    }

    @Test
    fun previousPhotoOpacitySettingStillDecodesAsLegacyData() {
        val restored = Json.decodeFromString<BackgroundSettings>(
            "{\"opacity\":24,\"panelOpacity\":68,\"blurDp\":7}",
        )

        assertEquals(24, restored.legacyImageOpacity)
        assertEquals(68, restored.panelOpacity)
        assertEquals(7, restored.panelBlur)
    }

    @Test
    fun unsupportedBackupVersionIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            KairosBackup(
                schemaVersion = KairosBackup.CURRENT_SCHEMA_VERSION + 1,
                people = emptyList(),
                circles = emptyList(),
                preferences = AppPreferences(),
            )
        }
    }
}
