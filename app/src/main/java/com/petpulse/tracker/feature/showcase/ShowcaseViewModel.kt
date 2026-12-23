package com.petpulse.tracker.feature.showcase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.preferences.HandednessMode
import com.petpulse.tracker.core.preferences.ThemeMode
import com.petpulse.tracker.core.preferences.UserPreferences
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ShowcaseViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val userPreferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences()
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setHandednessMode(mode: HandednessMode) {
        viewModelScope.launch {
            preferencesRepository.setHandednessMode(mode)
        }
    }

    fun setSelectedCity(city: String) {
        viewModelScope.launch {
            preferencesRepository.setSelectedCity(city)
        }
    }
}
