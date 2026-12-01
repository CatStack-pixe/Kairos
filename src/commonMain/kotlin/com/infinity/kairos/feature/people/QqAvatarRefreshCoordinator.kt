package com.infinity.kairos.feature.people

import com.infinity.kairos.domain.model.Person
import com.infinity.kairos.domain.platform.AvatarRemoteSource
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.domain.repository.KairosRepository
import com.infinity.kairos.logging.KairosLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.time.Clock

class QqAvatarRefreshCoordinator(
    private val repository: KairosRepository,
    private val avatarStorage: AvatarStorage,
    private val avatarRemoteSource: AvatarRemoteSource,
    private val nowEpochMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private val retryAfterEpochMillisByAvatar = mutableMapOf<Pair<String, String>, Long>()

    suspend fun refreshDue(): Int {
        val candidates = repository.observePeople().first()
            .filter { person -> person.qqAvatarNumber != null }
        val activeAvatars = candidates.mapNotNull { person ->
            person.qqAvatarNumber?.let { qqNumber -> person.id to qqNumber }
        }.toSet()
        retryAfterEpochMillisByAvatar.keys.retainAll(activeAvatars)
        var updatedCount = 0
        var failedCount = 0

        candidates.forEach { candidate ->
            val qqNumber = requireNotNull(candidate.qqAvatarNumber)
            val avatarKey = candidate.id to qqNumber
            val now = nowEpochMillis()
            val cachedBytes = candidate.avatarPath?.let { readCache(it) }
            if (
                !QqAvatarRefreshPolicy.isDue(
                    candidate.avatarLastFetchedAtEpochMillis,
                    now,
                    hasCachedAvatar = cachedBytes != null,
                ) ||
                now < (retryAfterEpochMillisByAvatar[avatarKey] ?: Long.MIN_VALUE)
            ) {
                return@forEach
            }

            try {
                val bytes = avatarRemoteSource.fetchQqAvatar(qqNumber)
                val updated = avatarStorage.snapshotMutex.withLock {
                    commitAvatarCache(candidate, cachedBytes, bytes)
                }
                if (updated) {
                    retryAfterEpochMillisByAvatar.remove(avatarKey)
                    updatedCount += 1
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                retryAfterEpochMillisByAvatar[avatarKey] =
                    nowEpochMillis() + RETRY_DELAY_MILLIS
                failedCount += 1
                KairosLogger.warn(
                    "QqAvatarRefresh",
                    "avatar refresh failed; previous image retained",
                )
            }
        }

        if (candidates.isNotEmpty()) {
            KairosLogger.info(
                "QqAvatarRefresh",
                "refresh completed; updated=$updatedCount, failed=$failedCount",
            )
        }
        return updatedCount
    }

    private suspend fun commitAvatarCache(
        candidate: Person,
        cachedBytes: ByteArray?,
        downloadedBytes: ByteArray,
    ): Boolean {
        val previousPath = candidate.avatarPath
        var stagedPath: String? = null
        try {
            val updatedPath = if (
                previousPath != null && cachedBytes?.contentEquals(downloadedBytes) == true
            ) {
                previousPath
            } else {
                // Keep the staged path even if the editor cancels the refresh during the write.
                withContext(NonCancellable) {
                    avatarStorage.write(candidate.id, downloadedBytes).also { stagedPath = it }
                }
            }
            coroutineContext.ensureActive()
            if (!repository.updateQqAvatarCache(candidate, updatedPath, nowEpochMillis())) return false
            stagedPath = null
            if (updatedPath != previousPath && previousPath != null) deleteCache(previousPath)
            return true
        } finally {
            stagedPath?.let { deleteCache(it) }
        }
    }

    private suspend fun readCache(path: String): ByteArray? = try {
        avatarStorage.read(path)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private suspend fun deleteCache(path: String) = withContext(NonCancellable) {
        try {
            avatarStorage.delete(path)
        } catch (_: Exception) {
            KairosLogger.warn("QqAvatarRefresh", "obsolete avatar cache could not be deleted")
        }
    }

    private companion object {
        const val RETRY_DELAY_MILLIS = 60L * 60 * 1_000
    }
}
