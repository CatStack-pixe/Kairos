package com.infinity.kairos.domain.platform

interface BackupGateway {
    suspend fun exportJson(): String
    suspend fun importJson(jsonText: String, replaceExisting: Boolean)
}
