package com.infinity.kairos.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.db.SqlDriver
import com.infinity.kairos.data.db.KairosDatabase
import com.infinity.kairos.data.db.SelectAvatarCache
import com.infinity.kairos.domain.model.AppPreferences
import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.Circle
import com.infinity.kairos.domain.model.February29Policy
import com.infinity.kairos.domain.model.LunarLeapPolicy
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.repository.KairosRepository
import com.infinity.kairos.logging.KairosLogger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

class SqlDelightKairosRepository(
    driver: SqlDriver,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : KairosRepository {
    private val database = KairosDatabase(driver)
    private val json = Json { ignoreUnknownKeys = true }

    override fun observePeople(): Flow<List<Person>> =
        database.personQueries.selectAll()
            .asFlow()
            .mapToList(dispatcher)
            .map { rows ->
                rows.map { row ->
                    Person(
                        id = row.id,
                        displayName = row.displayName,
                        birthday = Birthday(
                            calendar = CalendarKind.valueOf(row.birthdayCalendar),
                            month = row.birthdayMonth.toInt(),
                            day = row.birthdayDay.toInt(),
                            isLeapMonth = row.birthdayIsLeapMonth == 1L,
                            lunarLeapPolicy = LunarLeapPolicy.valueOf(row.lunarLeapPolicy),
                            february29Policy = February29Policy.valueOf(row.february29Policy),
                        ),
                        birthYear = row.birthYear?.toInt(),
                        fullName = row.fullName,
                        nickname = row.nickname,
                        phone = row.phone,
                        email = row.email,
                        socialHandle = row.socialHandle,
                        notes = row.notes,
                        extraFields = json.decodeFromString(row.extraFieldsJson),
                        avatarPath = row.avatarPath,
                        qqAvatarNumber = row.qqAvatarNumber,
                        avatarLastFetchedAtEpochMillis = row.avatarLastFetchedAtEpochMillis,
                        circleIds = database.circleQueries
                            .selectCircleIdsForPerson(row.id)
                            .executeAsList()
                            .toSet(),
                    )
                }
            }

    override suspend fun savePerson(person: Person, original: Person?) {
        KairosLogger.trace("PersonRepository", "save transaction started")
        try {
            database.transaction {
                val updatedPerson = if (original != null && person.id == original.id) {
                    val currentAvatar = database.personQueries.selectAvatarCache(person.id).executeAsOneOrNull()
                    person.mergeCurrentAvatar(original, currentAvatar)
                } else {
                    person
                }
                savePersonQueries(updatedPerson)
            }
            KairosLogger.info("PersonRepository", "save transaction committed")
        } catch (error: Throwable) {
            KairosLogger.error("PersonRepository", "save transaction failed", error)
            throw error
        }
    }

    private fun savePersonQueries(person: Person) {
        database.personQueries.upsertPerson(
            person.id,
            person.displayName,
            person.birthday.calendar.name,
            person.birthday.month.toLong(),
            person.birthday.day.toLong(),
            if (person.birthday.isLeapMonth) 1L else 0L,
            person.birthday.lunarLeapPolicy.name,
            person.birthday.february29Policy.name,
            person.birthYear?.toLong(),
            person.fullName,
            person.nickname,
            person.phone,
            person.email,
            person.socialHandle,
            person.notes,
            json.encodeToString(person.extraFields),
            person.avatarPath,
            person.qqAvatarNumber,
            person.avatarLastFetchedAtEpochMillis,
        )
        database.circleQueries.deletePersonCircleMemberships(person.id)
        person.circleIds.forEach { circleId ->
            database.circleQueries.insertPersonCircleMembership(person.id, circleId)
        }
    }

    override suspend fun updateQqAvatarCache(
        expected: Person,
        avatarPath: String,
        fetchedAtEpochMillis: Long,
    ): Boolean = database.transactionWithResult {
        val current = database.personQueries.selectAvatarCache(expected.id).executeAsOneOrNull()
        if (
            current == null ||
            expected.qqAvatarNumber == null ||
            current.qq_avatar_number != expected.qqAvatarNumber ||
            current.avatar_path != expected.avatarPath ||
            current.avatar_last_fetched_at_epoch_millis != expected.avatarLastFetchedAtEpochMillis
        ) {
            return@transactionWithResult false
        }
        database.personQueries.updateAvatarCache(avatarPath, fetchedAtEpochMillis, expected.id)
        true
    }

    override suspend fun deletePerson(personId: String) {
        database.transaction {
            database.circleQueries.deletePersonCircleMemberships(personId)
            database.personQueries.deletePerson(personId)
        }
    }

    override fun observeCircles(): Flow<List<Circle>> =
        database.circleQueries.selectAllCircles()
            .asFlow()
            .mapToList(dispatcher)
            .map { rows ->
                rows.map { Circle(id = it.id, name = it.name, colorArgb = it.colorArgb) }
            }

    override suspend fun saveCircle(circle: Circle) {
        saveCircleQuery(circle)
    }

    private fun saveCircleQuery(circle: Circle) {
        database.circleQueries.upsertCircle(circle.id, circle.name, circle.colorArgb)
    }

    override suspend fun deleteCircle(circleId: String) {
        database.transaction {
            database.circleQueries.deleteCircleMemberships(circleId)
            database.circleQueries.deleteCircle(circleId)
        }
    }

    override fun observePreferences(): Flow<AppPreferences> =
        database.preferenceQueries.selectAllPreferences()
            .asFlow()
            .mapToList(dispatcher)
            .map { rows ->
                val preferences = rows.associate { it.preferenceKey to it.preferenceJson }
                preferences["app"]
                    ?.let { json.decodeFromString<AppPreferences>(it) }
                    ?: AppPreferences()
            }

    override suspend fun savePreferences(preferences: AppPreferences) {
        savePreferencesQuery(preferences)
    }

    private fun savePreferencesQuery(preferences: AppPreferences) {
        database.preferenceQueries.upsertPreference("app", json.encodeToString(preferences))
    }

    override suspend fun restoreSnapshot(
        people: List<Person>,
        circles: List<Circle>,
        preferences: AppPreferences,
        replaceExisting: Boolean,
    ) {
        database.transaction {
            if (replaceExisting) {
                database.circleQueries.deleteAllPersonCircleMemberships()
                database.personQueries.deleteAllPeople()
                database.circleQueries.deleteAllCircles()
            }
            circles.forEach(::saveCircleQuery)
            people.forEach(::savePersonQueries)
            savePreferencesQuery(preferences)
        }
    }
}

internal fun Person.mergeCurrentAvatar(original: Person, current: SelectAvatarCache?): Person {
    if (current == null || avatarPath != original.avatarPath) return this

    // An edit can change the binding without selecting a replacement image.
    if (
        qqAvatarNumber != original.qqAvatarNumber ||
        avatarLastFetchedAtEpochMillis != original.avatarLastFetchedAtEpochMillis
    ) {
        return copy(avatarPath = current.avatar_path)
    }
    return copy(
        avatarPath = current.avatar_path,
        qqAvatarNumber = current.qq_avatar_number,
        avatarLastFetchedAtEpochMillis = current.avatar_last_fetched_at_epoch_millis,
    )
}
