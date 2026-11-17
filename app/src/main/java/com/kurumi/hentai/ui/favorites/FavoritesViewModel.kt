package com.kurumi.hentai.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kurumi.hentai.core.preferences.UserPreferences
import com.kurumi.hentai.core.di.ServiceLocator
import com.kurumi.hentai.domain.model.Video
import com.kurumi.hentai.data.repository.FavoritesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FavoritesViewModel(
    private val repository: FavoritesRepository,
    preferences: UserPreferences,
) : ViewModel() {

    val favorites: StateFlow<List<Video>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val incognito: StateFlow<Boolean> = preferences.settings
        .map { it.incognito }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun remove(videoId: String) {
        viewModelScope.launch { repository.remove(videoId) }
    }

    fun clearAll() {
        viewModelScope.launch { repository.clear() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                FavoritesViewModel(ServiceLocator.favoritesRepository, ServiceLocator.preferences)
            }
        }
    }
}
