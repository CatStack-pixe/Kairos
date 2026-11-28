package com.infinity.kairos

import com.infinity.kairos.domain.platform.AvatarStorage
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathDirectory
import platform.Foundation.NSSearchPathDomainMask
import platform.Foundation.NSSearchPathForDirectoriesInDomains

class IosAvatarStorage : AvatarStorage {
    private val manager = NSFileManager.defaultManager
    private val documentDirectory = NSSearchPathForDirectoriesInDomains(
        NSSearchPathDirectory.NSDocumentDirectory,
        NSSearchPathDomainMask.NSUserDomainMask,
        true,
    ).first() as String
    private val root = "$documentDirectory/Kairos/avatars"

    init {
        manager.createDirectoryAtPath(
            root,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
    }

    override suspend fun read(path: String): ByteArray? {
        if (!path.startsWith("$root/")) return null
        val data = manager.contentsAtPath(path) ?: return null
        val bytes = ByteArray(data.length.toInt())
        if (bytes.isEmpty()) return bytes
        bytes.usePinned { data.getBytes(it.addressOf(0), data.length) }
        return bytes
    }

    override suspend fun write(personId: String, data: ByteArray): String {
        val path = "$root/${personId.hashCode().toUInt().toString(16)}.img"
        val nativeData = if (data.isEmpty()) {
            NSData()
        } else {
            data.usePinned { NSData.create(bytes = it.addressOf(0), length = data.size.toULong()) }
        }
        nativeData.writeToFile(path, atomically = true)
        return path
    }

    override suspend fun delete(path: String) {
        if (path.startsWith("$root/")) {
            manager.removeItemAtPath(path, error = null)
        }
    }
}
