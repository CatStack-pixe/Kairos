package com.infinity.kairos.domain.platform

import com.infinity.kairos.domain.model.LivePreviewSettings

interface NotificationDebug {
    suspend fun status(): String
    suspend fun postTest(): String
    suspend fun startLiveTest(settings: LivePreviewSettings): String
    suspend fun cancelTests(): String
}
