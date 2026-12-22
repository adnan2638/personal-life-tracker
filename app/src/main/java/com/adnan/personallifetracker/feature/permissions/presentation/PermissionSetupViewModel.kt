package com.adnan.personallifetracker.feature.permissions.presentation

import androidx.lifecycle.ViewModel
import com.adnan.personallifetracker.feature.permissions.domain.PermissionSetupSummary
import com.adnan.personallifetracker.feature.permissions.domain.PermissionStatusSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class PermissionSetupViewModel @Inject constructor(
    private val statusSource: PermissionStatusSource,
) : ViewModel() {

    private val _state = MutableStateFlow(statusSource.evaluateAll())
    val state: StateFlow<PermissionSetupSummary> = _state.asStateFlow()

    fun refresh() {
        _state.value = statusSource.evaluateAll()
    }
}
