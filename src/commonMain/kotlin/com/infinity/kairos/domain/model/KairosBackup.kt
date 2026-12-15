package com.infinity.kairos.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class KairosBackup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val people: List<Person>,
    val circles: List<Circle>,
    val preferences: AppPreferences,
    val avatarBase64ByPersonId: Map<String, String> = emptyMap(),
    val backgroundBase64: String? = null,
) {
    init {
        require(schemaVersion == CURRENT_SCHEMA_VERSION)
        require(people.map(Person::id).distinct().size == people.size)
        require(circles.map(Circle::id).distinct().size == circles.size)
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}
