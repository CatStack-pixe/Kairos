package com.infinity.kairos.domain.platform

import kotlinx.coroutines.sync.Mutex

interface AvatarStorage {
    // Serializes operations that read a database snapshot together with its avatar files.
    val snapshotMutex: Mutex

    suspend fun read(path: String): ByteArray?
    suspend fun write(personId: String, data: ByteArray): String
    suspend fun delete(path: String)
}
