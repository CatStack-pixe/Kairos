package com.infinity.kairos

import com.infinity.kairos.domain.platform.BackupFileGateway
import com.infinity.kairos.domain.platform.BackupGateway
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import io.github.vinceglb.filekit.readString
import io.github.vinceglb.filekit.writeString

class AndroidBackupFileGateway(
    private val backupGateway: BackupGateway,
) : BackupFileGateway {
    override suspend fun exportBackup(): Boolean {
        val backup = backupGateway.exportJson()
        val file = FileKit.openFileSaver(
            suggestedName = "kairos-backup",
            defaultExtension = "json",
        ) ?: return false
        file.writeString(backup)
        return true
    }

    override suspend fun importBackup(replaceExisting: Boolean): Boolean {
        val file = FileKit.openFilePicker(type = FileKitType.File("json")) ?: return false
        backupGateway.importJson(file.readString(), replaceExisting)
        return true
    }
}
