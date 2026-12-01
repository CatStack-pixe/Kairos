package com.infinity.kairos.feature.people

object QqAvatarRefreshPolicy {
    const val REFRESH_INTERVAL_MILLIS = 24L * 60 * 60 * 1_000

    fun isDue(lastFetchedAtEpochMillis: Long?, nowEpochMillis: Long): Boolean =
        lastFetchedAtEpochMillis == null ||
            nowEpochMillis < lastFetchedAtEpochMillis ||
            nowEpochMillis - lastFetchedAtEpochMillis >= REFRESH_INTERVAL_MILLIS

    fun isDue(
        lastFetchedAtEpochMillis: Long?,
        nowEpochMillis: Long,
        hasCachedAvatar: Boolean,
    ): Boolean = !hasCachedAvatar || isDue(lastFetchedAtEpochMillis, nowEpochMillis)
}
