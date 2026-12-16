package com.infinity.kairos.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BackgroundSettings(
    val enabled: Boolean = true,
    val matchColors: Boolean = true,
    val panelOpacity: Int = 48,
    @SerialName("blurDp") val panelBlur: Int = 10,
    // Read older settings and backups without applying opacity to the photo itself.
    @SerialName("opacity") val legacyImageOpacity: Int = 100,
    val brightness: Int = 0,
    val saturation: Int = 100,
    val zoom: Int = 100,
    val horizontal: Int = 0,
    val vertical: Int = 0,
) {
    init {
        require(panelOpacity in 0..100)
        require(panelBlur in 0..48)
        require(legacyImageOpacity in 0..100)
        require(brightness in -100..100)
        require(saturation in 0..200)
        require(zoom in 50..300)
        require(horizontal in -100..100 && vertical in -100..100)
    }
}
