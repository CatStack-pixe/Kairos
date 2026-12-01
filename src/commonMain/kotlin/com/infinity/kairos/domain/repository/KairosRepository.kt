package com.infinity.kairos.domain.repository

import com.infinity.kairos.domain.model.Circle
import com.infinity.kairos.domain.model.AppPreferences
import com.infinity.kairos.domain.model.Person
import kotlinx.coroutines.flow.Flow

interface KairosRepository {
    fun observePeople(): Flow<List<Person>>
    suspend fun savePerson(person: Person, preserveAvatar: Boolean = false)
    suspend fun updateQqAvatarCache(
        expected: Person,
        avatarPath: String,
        fetchedAtEpochMillis: Long,
    ): Boolean
    suspend fun deletePerson(personId: String)
    fun observeCircles(): Flow<List<Circle>>
    suspend fun saveCircle(circle: Circle)
    suspend fun deleteCircle(circleId: String)
    fun observePreferences(): Flow<AppPreferences>
    suspend fun savePreferences(preferences: AppPreferences)
    suspend fun restoreSnapshot(
        people: List<Person>,
        circles: List<Circle>,
        preferences: AppPreferences,
        replaceExisting: Boolean,
    )
}
