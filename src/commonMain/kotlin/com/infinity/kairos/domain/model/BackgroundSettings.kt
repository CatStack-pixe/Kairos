package com.infinity.kairos.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class BackgroundSettings(
    val enabled: Boolean = true,
    val matchColors: Boolean = true,
    val panelOpacity: Int = 78,
    val blurDp: Int = 2,
    val opacity: Int = 100,
    val brightness: Int = 0,
    val saturation: Int = 100,
    val zoom: Int = 100,
    val horizontal: Int = 0,
    val vertical: Int = 0,
) {
    init {
        require(panelOpacity in 50..100)
        require(blurDp in 0..48)
        require(opacity in 0..100)
        require(brightness in -100..100)
        require(saturation in 0..200)
        require(zoom in 100..300)
        require(horizontal in -100..100 && vertical in -100..100)
    }
}
