package com.infinity.kairos.feature.people

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QqAvatarRefreshPolicyTest {
    @Test
    fun neverFetchedAvatarIsDueImmediately() {
        assertTrue(QqAvatarRefreshPolicy.isDue(null, nowEpochMillis))
    }

    @Test
    fun recentlyFetchedAvatarWaitsForDailyInterval() {
        assertFalse(QqAvatarRefreshPolicy.isDue(nowEpochMillis, nowEpochMillis))
        assertFalse(
            QqAvatarRefreshPolicy.isDue(
                nowEpochMillis,
                nowEpochMillis + QqAvatarRefreshPolicy.REFRESH_INTERVAL_MILLIS - 1,
            ),
        )
    }

    @Test
    fun staleOrFutureDatedAvatarIsRefreshed() {
        assertTrue(
            QqAvatarRefreshPolicy.isDue(
                nowEpochMillis,
                nowEpochMillis + QqAvatarRefreshPolicy.REFRESH_INTERVAL_MILLIS,
            ),
        )
        assertTrue(QqAvatarRefreshPolicy.isDue(nowEpochMillis + 1, nowEpochMillis))
    }

    @Test
    fun missingAvatarCacheIsDueEvenWhenRecentlyFetched() {
        assertTrue(
            QqAvatarRefreshPolicy.isDue(
                nowEpochMillis,
                nowEpochMillis,
                hasCachedAvatar = false,
            ),
        )
        assertFalse(
            QqAvatarRefreshPolicy.isDue(
                nowEpochMillis,
                nowEpochMillis,
                hasCachedAvatar = true,
            ),
        )
    }

    private companion object {
        const val nowEpochMillis = 1_800_000_000_000L
    }
}
