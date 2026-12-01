package com.infinity.kairos

import com.infinity.kairos.domain.platform.AvatarStorage
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.div
import io.github.vinceglb.filekit.filesDir
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.readBytes
import io.github.vinceglb.filekit.write
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlin.random.Random
import kotlin.time.Clock

class IosAvatarStorage : AvatarStorage {
    override val snapshotMutex = Mutex()

    private val root = FileKit.filesDir
    private val rootPath = root.path.trimEnd('/') + "/"

    override suspend fun read(path: String): ByteArray? {
        if (!path.startsWith(rootPath)) return null
        return try {
            PlatformFile(path).readBytes()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun write(personId: String, data: ByteArray): String {
        val suffix = Random.nextInt().toUInt().toString(16)
        val file = root / "kairos-avatar-${personId.hashCode().toUInt()}-${Clock.System.now().toEpochMilliseconds()}-$suffix.img"
        file.write(data)
        return file.path
    }

    override suspend fun delete(path: String) {
        if (path.startsWith(rootPath)) {
            PlatformFile(path).delete(mustExist = false)
        }
    }
}
