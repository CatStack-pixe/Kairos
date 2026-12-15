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
        val preferences = repository.observePreferences().first()
        val background = preferences.appearance.backgroundPath?.let { avatarStorage.read(it) }
        val backup = KairosBackup(
            people = people.map { it.copy(avatarPath = null) },
            circles = repository.observeCircles().first(),
            preferences = preferences.copy(appearance = preferences.appearance.copy(backgroundPath = null)),
            avatarBase64ByPersonId = avatars,
            backgroundBase64 = background?.let { Base64.encode(it) },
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
        val previous = repository.observePreferences().first().appearance
        val existingPeople = repository.observePeople().first()
        val existingPeopleById = existingPeople.associateBy(Person::id)
        val background = backup.backgroundBase64?.let { encoded ->
            require(encoded.length <= ((MAX_BACKGROUND_BYTES + 2) / 3) * 4) { "Background image too large" }
            Base64.decode(encoded)
        }
        val decodedAvatars = backup.avatarBase64ByPersonId.mapValues { (_, encoded) ->
            Base64.decode(encoded)
        }
        val staged = StagedImages(avatarStorage)
        val obsolete = existingPeople.mapNotNullTo(mutableSetOf(), Person::avatarPath)
        previous.backgroundPath?.let(obsolete::add)

        try {
            // Only a newly staged file or an existing local reference can supply the path.
            val incoming = backup.preferences.appearance
            val appearance = when {
                background != null -> incoming.copy(backgroundPath = staged.writeBackground(background))
                replaceExisting || previous.backgroundPath == null -> incoming.copy(backgroundPath = null)
                else -> incoming.copy(backgroundPath = previous.backgroundPath, background = previous.background)
            }
            appearance.backgroundPath?.let(obsolete::remove)
            val restoredPeople = backup.people.map { person ->
                val avatarPath = when {
                    decodedAvatars.containsKey(person.id) -> staged.write(person.id, decodedAvatars.getValue(person.id))
                    !replaceExisting -> existingPeopleById[person.id]?.avatarPath
                    else -> null
                }
                avatarPath?.let(obsolete::remove)
                person.copy(avatarPath = avatarPath)
            }
            if (!replaceExisting) {
                val incomingIds = restoredPeople.mapTo(mutableSetOf(), Person::id)
                existingPeople.forEach { person ->
                    if (person.id !in incomingIds) person.avatarPath?.let(obsolete::remove)
                }
            }

            repository.restoreSnapshot(
                people = restoredPeople,
                circles = backup.circles,
                preferences = backup.preferences.copy(appearance = appearance),
                replaceExisting = replaceExisting,
            )
        } catch (failure: Throwable) {
            staged.rollback()
            throw failure
        }

        obsolete.forEach { avatarStorage.deleteImage(it) }
    }
}
