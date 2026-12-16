package com.infinity.kairos.data

import com.infinity.kairos.domain.model.AppPreferences
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.domain.repository.KairosRepository
import com.infinity.kairos.logging.KairosLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

internal const val MAX_BACKGROUND_BYTES = 10 * 1024 * 1024

internal class BackgroundStore(
    private val repository: KairosRepository,
    private val avatarStorage: AvatarStorage,
) {
    suspend fun replace(bytes: ByteArray?): Unit = withContext(Dispatchers.Default) {
        avatarStorage.snapshotMutex.withLock {
            val staged = StagedImages(avatarStorage)
            val obsolete = try {
                val path = bytes?.let { staged.writeBackground(it) }
                val preferences = repository.observePreferences().first()
                val appearance = preferences.appearance
                val previous = appearance.backgroundPath?.takeUnless { old ->
                    old == path || repository.observePeople().first().any { it.avatarPath == old }
                }
                val updated = appearance.copy(
                    backgroundPath = path,
                    background = if (path != null) {
                        appearance.background.copy(enabled = true)
                    } else {
                        appearance.background
                    },
                )
                repository.savePreferences(preferences.copy(appearance = updated))
                previous
            } catch (failure: Throwable) {
                staged.rollback()
                throw failure
            }
            if (obsolete != null) avatarStorage.deleteImage(obsolete)
        }
    }

    suspend fun savePreferences(preferences: AppPreferences) = avatarStorage.snapshotMutex.withLock {
        // A settings callback may still hold the path from before an image change.
        val current = repository.observePreferences().first().appearance
        val appearance = preferences.appearance
        val updated = if (appearance.backgroundPath == current.backgroundPath) {
            appearance
        } else {
            appearance.copy(backgroundPath = current.backgroundPath, background = current.background)
        }
        repository.savePreferences(preferences.copy(appearance = updated))
    }
}

internal class StagedImages(private val storage: AvatarStorage) {
    private val paths = mutableListOf<String>()

    suspend fun writeBackground(bytes: ByteArray): String {
        require(isValidBackground(bytes) && canDecodeBackground(bytes)) { "Invalid background image" }
        return write("background", bytes)
    }

    suspend fun write(id: String, bytes: ByteArray): String {
        // Record the new path even if cancellation arrives while writing the file.
        val path = withContext(NonCancellable) { storage.write(id, bytes).also(paths::add) }
        coroutineContext.ensureActive()
        return path
    }

    suspend fun rollback() {
        paths.forEach { storage.deleteImage(it) }
    }
}

internal suspend fun AvatarStorage.deleteImage(path: String) = withContext(NonCancellable) {
    try {
        delete(path)
    } catch (_: Exception) {
        KairosLogger.warn("ImageStorage", "could not remove obsolete image")
    }
}
