package com.infinity.kairos.domain.platform

interface AvatarStorage {
    suspend fun read(path: String): ByteArray?
    suspend fun write(personId: String, data: ByteArray): String
    suspend fun delete(path: String)
}
