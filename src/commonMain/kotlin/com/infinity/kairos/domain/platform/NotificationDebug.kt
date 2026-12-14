package com.infinity.kairos.domain.platform

interface NotificationDebug {
    suspend fun status(): String
    suspend fun postTest(): String
    suspend fun startLiveTest(): String
    suspend fun cancelTests(): String
}
