package com.infinity.kairos.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Person(
    val id: String,
    val displayName: String,
    val birthday: Birthday,
    val birthYear: Int? = null,
    val fullName: String? = null,
    val nickname: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val socialHandle: String? = null,
    val notes: String? = null,
    val extraFields: Map<String, String> = emptyMap(),
    val avatarPath: String? = null,
    val qqAvatarNumber: String? = null,
    val avatarLastFetchedAtEpochMillis: Long? = null,
    val circleIds: Set<String> = emptySet(),
) {
    init {
        require(id.isNotBlank())
        require(displayName.isNotBlank())
        require(birthYear == null || birthYear in 1..9999)
        require(
            qqAvatarNumber == null ||
                (qqAvatarNumber.length in 5..12 && qqAvatarNumber.all { it in '0'..'9' }),
        )
        require(avatarLastFetchedAtEpochMillis == null || avatarLastFetchedAtEpochMillis >= 0)
    }
}
