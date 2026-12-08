package com.adnan.personallifetracker.feature.wellbeing.domain

import android.graphics.drawable.Drawable
import java.time.LocalDate

interface UsageStatsRepository {
    fun checkPermission(): UsagePermissionStatus
    suspend fun loadSnapshot(referenceDate: LocalDate = LocalDate.now()): WellbeingSnapshot
    fun loadAppIcon(packageName: String): Drawable?
}
