package com.infinity.kairos

import android.content.Context
import com.infinity.kairos.domain.platform.AvatarStorage
import java.io.File
import kotlinx.coroutines.sync.Mutex

class AndroidAvatarStorage(context: Context) : AvatarStorage {
    override val snapshotMutex = Mutex()

    private val root = File(context.filesDir, "avatars").apply { mkdirs() }
    private val rootPath = root.canonicalPath + File.separator

    override suspend fun read(path: String): ByteArray? =
        safeFile(path)?.takeIf(File::isFile)?.readBytes()

    override suspend fun write(personId: String, data: ByteArray): String {
        val fileName = "${personId.hashCode().toUInt().toString(16)}-${System.nanoTime()}.img"
        val file = File(root, fileName)
        file.writeBytes(data)
        return file.canonicalPath
    }

    override suspend fun delete(path: String) {
        safeFile(path)?.delete()
    }

    private fun safeFile(path: String): File? =
        runCatching { File(path).canonicalFile }
            .getOrNull()
            ?.takeIf { it.path.startsWith(rootPath) }
}
