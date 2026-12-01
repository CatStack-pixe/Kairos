package com.infinity.kairos.data

import com.infinity.kairos.domain.model.KairosBackup
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.domain.platform.BackupGateway
import com.infinity.kairos.domain.repository.KairosRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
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
    override suspend fun exportJson(): String = avatarStorage.snapshotMutex.withLock {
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
        json.encodeToString(backup)
    }

    override suspend fun importJson(jsonText: String, replaceExisting: Boolean): Unit =
        avatarStorage.snapshotMutex.withLock {
            importSnapshot(jsonText, replaceExisting)
        }

    @OptIn(ExperimentalEncodingApi::class)
    private suspend fun importSnapshot(jsonText: String, replaceExisting: Boolean) {
        val backup = json.decodeFromString<KairosBackup>(jsonText)
        val existingPeople = repository.observePeople().first()
        val existingPeopleById = existingPeople.associateBy(Person::id)
        val decodedAvatars = backup.avatarBase64ByPersonId.mapValues { (_, encoded) ->
            Base64.decode(encoded)
        }
        val stagedAvatarPaths = mutableListOf<String>()

        try {
            val restoredPeople = backup.people.map { person ->
                val avatarPath = when {
                    decodedAvatars.containsKey(person.id) -> {
                        avatarStorage.write(person.id, decodedAvatars.getValue(person.id))
                            .also(stagedAvatarPaths::add)
                    }
                    !replaceExisting -> existingPeopleById[person.id]?.avatarPath
                    else -> null
                }
                person.copy(avatarPath = avatarPath)
            }

            repository.restoreSnapshot(
                people = restoredPeople,
                circles = backup.circles,
                preferences = backup.preferences,
                replaceExisting = replaceExisting,
            )
        } catch (failure: Throwable) {
            stagedAvatarPaths.forEach { path -> runCatching { avatarStorage.delete(path) } }
            throw failure
        }

        val replacedAvatarPaths = existingPeople.mapNotNull { existing ->
            val incoming = backup.people.firstOrNull { it.id == existing.id }
            val avatarChanged = replaceExisting || (incoming != null && incoming.id in decodedAvatars)
            existing.avatarPath.takeIf { avatarChanged }
        }
        replacedAvatarPaths
            .filterNot { it in stagedAvatarPaths }
            .distinct()
            .forEach { path -> runCatching { avatarStorage.delete(path) } }
    }
}
