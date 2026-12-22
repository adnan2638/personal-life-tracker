package com.adnan.personallifetracker.feature.prayertimes.presentation

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adnan.personallifetracker.feature.prayertimes.domain.AsrMadhhab
import com.adnan.personallifetracker.feature.prayertimes.domain.DailyPrayerTimes
import com.adnan.personallifetracker.feature.prayertimes.domain.NextPrayerInfo
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerAdjustments
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerCalculationMethod
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerCalculationSettings
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerLocation
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerSettingsRepository
import com.adnan.personallifetracker.feature.prayertimes.domain.PrayerTimeCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PrayerTimesUiState(
    val settings: PrayerCalculationSettings = PrayerCalculationSettings(),
    val todayTimes: DailyPrayerTimes? = null,
    val nextPrayer: NextPrayerInfo? = null,
    val isLoading: Boolean = true,
)

@HiltViewModel
class PrayerTimesViewModel @Inject constructor(
    private val repository: PrayerSettingsRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val state: StateFlow<PrayerTimesUiState> = repository.observeSettings()
        .map { settings ->
            val now = LocalDateTime.now()
            PrayerTimesUiState(
                settings = settings,
                todayTimes = PrayerTimeCalculator.calculate(LocalDate.now(), settings),
                nextPrayer = PrayerTimeCalculator.nextPrayer(now, settings),
                isLoading = false,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PrayerTimesUiState(),
        )

    fun setMethod(method: PrayerCalculationMethod) {
        viewModelScope.launch { repository.updateMethod(method) }
    }

    fun setAsrMadhhab(madhhab: AsrMadhhab) {
        viewModelScope.launch { repository.updateAsrMadhhab(madhhab) }
    }

    fun setLocation(location: PrayerLocation) {
        viewModelScope.launch { repository.updateLocation(location) }
    }

    fun setAdjustments(adjustments: PrayerAdjustments) {
        viewModelScope.launch { repository.updateAdjustments(adjustments) }
    }

    @SuppressLint("MissingPermission")
    fun detectDeviceLocation() {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        val loc = providers.firstNotNullOfOrNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        } ?: return

        setLocation(
            PrayerLocation(
                cityName = "Current Location (%.2f, %.2f)".format(loc.latitude, loc.longitude),
                latitude = loc.latitude,
                longitude = loc.longitude,
                isAutoDetected = true,
            ),
        )
    }
}
