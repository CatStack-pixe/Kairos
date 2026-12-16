package com.infinity.kairos.data

import com.infinity.kairos.domain.model.AppPreferences
import com.infinity.kairos.domain.model.AppearanceSettings
import com.infinity.kairos.domain.model.BackgroundSettings
import com.infinity.kairos.domain.model.Birthday
import com.infinity.kairos.domain.model.CalendarKind
import com.infinity.kairos.domain.model.Circle
import com.infinity.kairos.domain.model.KairosBackup
import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.model.ThemeMode
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.domain.repository.KairosRepository
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackgroundStoreTest {
    private val repository = TestRepository()
    private val storage = TestStorage()
    private val store = BackgroundStore(repository, storage)
    private val backups = SqlDelightBackupGateway(repository, storage)
    private val image = ByteArrayOutputStream().use { output ->
        ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "jpg", output)
        output.toByteArray()
    }

    @Test
    fun replacingImagePreservesOtherSettingsAndDiscardsOldPath() = runBlocking {
        val original = repository.preferences
        store.replace(image)
        val current = repository.preferences.appearance
        assertTrue(current.background.enabled)
        assertEquals(19, current.background.panelBlur)
        assertContentEquals(image, storage.files[current.backgroundPath])
        assertFalse("old.img" in storage.files)

        store.savePreferences(original.copy(appearance = original.appearance.copy(mode = ThemeMode.DARK)))
        assertEquals(current.copy(mode = ThemeMode.DARK), repository.preferences.appearance)
        store.replace(null)
        assertTrue(storage.files.isEmpty())
        assertNull(repository.preferences.appearance.backgroundPath)
    }

    @Test
    fun failedPreferenceSaveLeavesOriginalImageIntact() = runBlocking {
        repository.failSave = true
        assertFailsWith<IllegalStateException> { store.replace(image) }
        assertEquals("old.img", repository.preferences.appearance.backgroundPath)
        assertEquals(setOf("old.img"), storage.files.keys)
    }

    @Test
    fun backupRoundTripRestoresBytesToFreshLocalFile() = runBlocking {
        store.replace(image)
        val appearance = repository.preferences.appearance
        val path = requireNotNull(appearance.backgroundPath)
        val backup = backups.exportJson()
        assertFalse(backup.contains(path))
        backups.importJson(backup, replaceExisting = true)
        val restored = repository.preferences.appearance
        assertEquals(appearance.background, restored.background)
        assertContentEquals(image, storage.files[restored.backgroundPath])
        assertFalse(path in storage.files)
    }

    @Test
    fun backupWithoutImageCannotInjectPathsOrRemoveBackgroundOnMerge() = runBlocking {
        val forged = AppPreferences(appearance = AppearanceSettings(backgroundPath = "untrusted.img"))
        val json = Json.encodeToString(KairosBackup(people = emptyList(), circles = emptyList(), preferences = forged))
        val original = repository.preferences.appearance
        backups.importJson(json, replaceExisting = false)
        assertEquals(original, repository.preferences.appearance)
        assertTrue("old.img" in storage.files)
        backups.importJson(json, replaceExisting = true)
        assertNull(repository.preferences.appearance.backgroundPath)
        assertTrue(storage.files.isEmpty())
    }

    @Test
    fun clearingSharedPathDoesNotDeleteAvatar() = runBlocking {
        repository.people = listOf(
            Person("p1", "Kairos", Birthday(CalendarKind.GREGORIAN, 1, 1), avatarPath = "old.img"),
        )
        store.replace(null)
        assertNull(repository.preferences.appearance.backgroundPath)
        assertTrue("old.img" in storage.files)
    }

    @Test
    fun failedRestoreRollsBackBothStagedImages() = runBlocking {
        store.replace(image)
        repository.people = listOf(
            Person("p1", "Kairos", Birthday(CalendarKind.GREGORIAN, 1, 1), avatarPath = "avatar.img"),
        )
        storage.files["avatar.img"] = image
        val before = storage.files.keys.toSet()
        val backup = backups.exportJson()
        repository.failSave = true
        assertFailsWith<IllegalStateException> { backups.importJson(backup, replaceExisting = true) }
        assertEquals(before, storage.files.keys)
    }

    @Test
    fun truncatedBackupImageCannotReplaceTheCurrentPhoto() = runBlocking {
        store.replace(image)
        val previous = repository.preferences
        val path = requireNotNull(previous.appearance.backgroundPath)
        val truncated = image.copyOf(image.size / 2)
        val backup = KairosBackup(
            people = emptyList(),
            circles = emptyList(),
            preferences = AppPreferences(),
            backgroundBase64 = java.util.Base64.getEncoder().encodeToString(truncated),
        )

        assertFailsWith<IllegalArgumentException> { backups.importJson(Json.encodeToString(backup), true) }
        assertEquals(previous, repository.preferences)
        assertEquals(setOf(path), storage.files.keys)
        assertContentEquals(image, storage.files[path])
    }

    @Test
    fun invalidImageRejectedBeforeRestore() = runBlocking {
        val backup = KairosBackup(
            people = emptyList(),
            circles = emptyList(),
            preferences = AppPreferences(),
            backgroundBase64 = "aGVsbG8=",
        )
        assertFailsWith<IllegalArgumentException> {
            backups.importJson(Json.encodeToString(backup), replaceExisting = true)
        }
        assertEquals("old.img", repository.preferences.appearance.backgroundPath)
        assertEquals(setOf("old.img"), storage.files.keys)
    }

    private class TestStorage : AvatarStorage {
        override val snapshotMutex = Mutex()
        val files = mutableMapOf("old.img" to byteArrayOf(1))
        private var counter = 0

        override suspend fun read(path: String) = files[path]

        override suspend fun write(personId: String, data: ByteArray): String =
            "local-${++counter}.img".also { files[it] = data }

        override suspend fun delete(path: String) {
            files.remove(path)
        }
    }

    private class TestRepository : KairosRepository {
        var people = emptyList<Person>()
        var preferences = AppPreferences(
            appearance = AppearanceSettings(
                backgroundPath = "old.img",
                background = BackgroundSettings(enabled = false, panelBlur = 19),
            ),
        )
        var failSave = false

        override fun observePeople() = flowOf(people)
        override fun observeCircles() = flowOf(emptyList<Circle>())
        override fun observePreferences() = flowOf(preferences)

        override suspend fun savePreferences(preferences: AppPreferences) {
            check(!failSave)
            this.preferences = preferences
        }

        override suspend fun restoreSnapshot(
            people: List<Person>,
            circles: List<Circle>,
            preferences: AppPreferences,
            replaceExisting: Boolean,
        ) {
            savePreferences(preferences)
            this.people = people
        }

        override suspend fun savePerson(person: Person, original: Person?): Unit = error("Unexpected save")
        override suspend fun deletePerson(personId: String): Unit = error("Unexpected delete")
        override suspend fun saveCircle(circle: Circle): Unit = error("Unexpected save")
        override suspend fun deleteCircle(circleId: String): Unit = error("Unexpected delete")
        override suspend fun updateQqAvatarCache(expected: Person, avatarPath: String, fetchedAtEpochMillis: Long) =
            error("Unexpected cache update")
    }
}
