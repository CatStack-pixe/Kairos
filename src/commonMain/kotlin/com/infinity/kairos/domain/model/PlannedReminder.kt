package com.infinity.kairos.domain.model

import kotlinx.datetime.LocalDate

data class PlannedReminder(
    val id: String,
    val personId: String,
    val title: String,
    val body: String,
    val date: LocalDate,
    val hour: Int,
    val minute: Int,
)
