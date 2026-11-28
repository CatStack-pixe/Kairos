package com.infinity.kairos.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Circle(
    val id: String,
    val name: String,
    val colorArgb: Long,
) {
    init {
        require(id.isNotBlank())
        require(name.isNotBlank())
    }
}
