package com.kurumi.hentai.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kurumi.hentai.core.preferences.UserPreferences
import com.kurumi.hentai.core.di.ServiceLocator
import com.kurumi.hentai.domain.model.HistoryItem
import com.kurumi.hentai.data.repository.HistoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(
    private val repository: HistoryRepository,
    preferences: UserPreferences,
) : ViewModel() {

    val history: StateFlow<List<HistoryItem>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val incognito: StateFlow<Boolean> = preferences.settings
        .map { it.incognito }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun clearAll() {
        viewModelScope.launch { repository.clear() }
    }

    fun remove(videoId: String) {
        viewModelScope.launch { repository.remove(videoId) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HistoryViewModel(ServiceLocator.historyRepository, ServiceLocator.preferences)
            }
        }
    }
}
