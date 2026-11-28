package com.infinity.kairos.data

import com.infinity.kairos.domain.model.KairosBackup
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.domain.platform.BackupGateway
import com.infinity.kairos.domain.repository.KairosRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

class SqlDelightBackupGateway(
    private val repository: KairosRepository,
    private val avatarStorage: AvatarStorage,
) : BackupGateway {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    @OptIn(ExperimentalEncodingApi::class)
    override suspend fun exportJson(): String {
        val people = repository.observePeople().first()
        val avatars = people.mapNotNull { person ->
            person.avatarPath?.let { path ->
                avatarStorage.read(path)?.let { bytes ->
                    person.id to Base64.encode(bytes)
                }
            }
        }.toMap()
        val backup = KairosBackup(
            people = people.map { it.copy(avatarPath = null) },
            circles = repository.observeCircles().first(),
            preferences = repository.observePreferences().first(),
            avatarBase64ByPersonId = avatars,
        )
        return json.encodeToString(backup)
    }

    @OptIn(ExperimentalEncodingApi::class)
    override suspend fun importJson(jsonText: String, replaceExisting: Boolean) {
        val backup = json.decodeFromString<KairosBackup>(jsonText)
        val existingPeople = repository.observePeople().first()
        val existingCircles = repository.observeCircles().first()
        val existingPeopleById = existingPeople.associateBy(Person::id)
        val decodedAvatars = backup.avatarBase64ByPersonId.mapValues { (_, encoded) ->
            Base64.decode(encoded)
        }

        if (replaceExisting) {
            existingPeople.forEach { person ->
                person.avatarPath?.let { avatarStorage.delete(it) }
                repository.deletePerson(person.id)
            }
            existingCircles.forEach { repository.deleteCircle(it.id) }
        }

        val restoredPeople = backup.people.map { person ->
            val avatarPath = when {
                decodedAvatars[person.id] != null ->
                    avatarStorage.write(person.id, decodedAvatars.getValue(person.id))
                !replaceExisting -> existingPeopleById[person.id]?.avatarPath ?: person.avatarPath
                else -> null
            }
            person.copy(avatarPath = avatarPath)
        }

        backup.circles.forEach { repository.saveCircle(it) }
        restoredPeople.forEach { repository.savePerson(it) }
        repository.savePreferences(backup.preferences)
    }
}
