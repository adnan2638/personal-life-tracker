package com.adnan.personallifetracker.feature.habits.domain

data class CreateHabitCommand(
    val name: String,
    val notes: String? = null,
    val frequency: HabitFrequency = HabitFrequency.WEEKLY,
    val targetPerWeek: Int = 7,
    val expectedTime: String? = null,
    val reminderEnabled: Boolean = false,
)

data class UpdateHabitCommand(
    val id: String,
    val name: String,
    val notes: String? = null,
    val frequency: HabitFrequency = HabitFrequency.WEEKLY,
    val targetPerWeek: Int = 7,
    val expectedTime: String? = null,
    val reminderEnabled: Boolean = false,
)
