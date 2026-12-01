package com.infinity.kairos.feature.people

import com.infinity.kairos.domain.model.AppPreferences
import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.Circle
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarRemoteSource
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.domain.repository.KairosRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlin.test.Test
import kotlin.test.assertEquals

class QqAvatarRefreshCoordinatorTest {
    @Test
    fun discardsStagedFileWhenAvatarBindingChangedDuringDownload() = runBlocking {
        val repository = TestRepository()
        val storage = TestStorage()
        val coordinator = coordinator(repository, storage) {
            repository.avatarCacheMatches = false
        }

        assertEquals(0, coordinator.refreshDue())
        assertEquals(listOf("staged.img"), storage.deleted)
        assertEquals(1, repository.updateAttempts)
    }

    @Test
    fun cancellationDuringFileWriteCleansUpWithoutUpdatingContact() = runBlocking {
        val repository = TestRepository()
        val writeStarted = CompletableDeferred<Unit>()
        val finishWrite = CompletableDeferred<Unit>()
        val storage = TestStorage {
            writeStarted.complete(Unit)
            finishWrite.await()
        }
        val coordinator = coordinator(repository, storage) {}

        val refresh = launch { coordinator.refreshDue() }
        writeStarted.await()
        refresh.cancel()
        finishWrite.complete(Unit)
        refresh.cancelAndJoin()

        assertEquals(listOf("staged.img"), storage.deleted)
        assertEquals(0, repository.updateAttempts)
    }

    private fun coordinator(
        repository: TestRepository,
        storage: TestStorage,
        onDownload: () -> Unit,
    ) = QqAvatarRefreshCoordinator(repository, storage, object : AvatarRemoteSource {
        override suspend fun fetchQqAvatar(qqNumber: String): ByteArray {
            onDownload()
            return byteArrayOf(2)
        }

        override suspend fun fetchWechatAvatar(avatarUrl: String): ByteArray = unused()
    })

    private class TestStorage(private val onWrite: suspend () -> Unit = {}) : AvatarStorage {
        override val snapshotMutex = Mutex()
        val deleted = mutableListOf<String>()

        override suspend fun read(path: String) = byteArrayOf(1)

        override suspend fun write(personId: String, data: ByteArray): String {
            onWrite()
            return "staged.img"
        }

        override suspend fun delete(path: String) {
            deleted.add(path)
        }
    }

    private class TestRepository : KairosRepository {
        var avatarCacheMatches = true
        var updateAttempts = 0

        override fun observePeople() = flowOf(listOf(Person(
            id = "person",
            displayName = "Person",
            birthday = Birthday(CalendarKind.GREGORIAN, 12, 2),
            avatarPath = "current.img",
            qqAvatarNumber = "12345678",
        )))

        override suspend fun updateQqAvatarCache(
            expected: Person,
            avatarPath: String,
            fetchedAtEpochMillis: Long,
        ): Boolean {
            updateAttempts += 1
            return avatarCacheMatches
        }

        override suspend fun savePerson(person: Person, preserveAvatar: Boolean): Unit = unused()
        override suspend fun deletePerson(personId: String): Unit = unused()
        override fun observeCircles() = flowOf(emptyList<Circle>())
        override suspend fun saveCircle(circle: Circle): Unit = unused()
        override suspend fun deleteCircle(circleId: String): Unit = unused()
        override fun observePreferences() = flowOf(AppPreferences())
        override suspend fun savePreferences(preferences: AppPreferences): Unit = unused()
        override suspend fun restoreSnapshot(
            people: List<Person>,
            circles: List<Circle>,
            preferences: AppPreferences,
            replaceExisting: Boolean,
        ): Unit = unused()
    }

    private companion object {
        fun unused(): Nothing = error("Unexpected repository or remote call")
    }
}
