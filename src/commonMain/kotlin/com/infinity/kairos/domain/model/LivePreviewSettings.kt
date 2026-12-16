package com.infinity.kairos.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class LivePreviewSettings(
    val showCountdown: Boolean = false,
    val durationSeconds: Int = 30,
) {
    init {
        require(durationSeconds in MIN_SECONDS..MAX_SECONDS)
    }

    companion object {
        const val MIN_SECONDS = 5
        const val MAX_SECONDS = 120
    }
}
