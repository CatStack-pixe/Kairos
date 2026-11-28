package com.infinity.kairos.domain.platform

interface BackupFileGateway {
    suspend fun exportBackup(): Boolean
    suspend fun importBackup(replaceExisting: Boolean): Boolean
}
