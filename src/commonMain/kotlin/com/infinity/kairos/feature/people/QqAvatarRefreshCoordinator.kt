package com.infinity.kairos.feature.people

import com.infinity.kairos.domain.platform.AvatarRemoteSource
import com.infinity.kairos.domain.platform.AvatarStorage
import com.infinity.kairos.domain.repository.KairosRepository
import com.infinity.kairos.logging.KairosLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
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
            val cachedBytes = candidate.avatarPath?.let { path ->
                runCatching { avatarStorage.read(path) }.getOrNull()
            }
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

            var stagedAvatarPath: String? = null
            try {
                val bytes = avatarRemoteSource.fetchQqAvatar(qqNumber)
                val current = repository.observePeople().first()
                    .firstOrNull { it.id == candidate.id }
                    ?.takeIf { it.qqAvatarNumber == qqNumber }
                    ?: return@forEach
                val previousPath = current.avatarPath
                val previousBytes = previousPath?.let { path ->
                    runCatching { avatarStorage.read(path) }.getOrNull()
                }
                val updatedPath = if (previousBytes?.contentEquals(bytes) == true) {
                    previousPath
                } else {
                    avatarStorage.write(current.id, bytes).also { stagedAvatarPath = it }
                }

                repository.savePerson(
                    current.copy(
                        avatarPath = updatedPath,
                        avatarLastFetchedAtEpochMillis = nowEpochMillis(),
                    ),
                )
                stagedAvatarPath = null
                retryAfterEpochMillisByAvatar.remove(avatarKey)
                if (updatedPath != previousPath && previousPath != null) {
                    runCatching { avatarStorage.delete(previousPath) }
                        .onFailure {
                            KairosLogger.warn(
                                "QqAvatarRefresh",
                                "obsolete avatar cache could not be deleted",
                            )
                        }
                }
                updatedCount += 1
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                stagedAvatarPath?.let { path ->
                    runCatching { avatarStorage.delete(path) }
                }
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

    private companion object {
        const val RETRY_DELAY_MILLIS = 60L * 60 * 1_000
    }
}
