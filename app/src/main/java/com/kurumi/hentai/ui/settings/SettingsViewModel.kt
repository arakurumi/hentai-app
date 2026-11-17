package com.kurumi.hentai.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kurumi.hentai.core.preferences.AppLockCredential
import com.kurumi.hentai.core.preferences.AppLockHasher
import com.kurumi.hentai.core.preferences.CatalogConfig
import com.kurumi.hentai.core.preferences.LockType
import com.kurumi.hentai.core.preferences.ThemeMode
import com.kurumi.hentai.core.preferences.UserPreferences
import com.kurumi.hentai.data.source.SourceInfo
import com.kurumi.hentai.data.source.SourceRegistry
import com.kurumi.hentai.core.di.ServiceLocator
import com.kurumi.hentai.ui.lock.AppLockGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val incognito: Boolean = false,
    val catalog: CatalogConfig = CatalogConfig.Default,
    val appLock: AppLockCredential = AppLockCredential.None,
    val sources: List<SourceInfo> = emptyList(),
) {
    val selectedSource: SourceInfo?
        get() = sources.firstOrNull { it.id == catalog.sourceId }
}

class SettingsViewModel(
    private val preferences: UserPreferences,
    private val sources: SourceRegistry,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = preferences.settings
        .map { settings ->
            SettingsUiState(
                themeMode = settings.themeMode,
                incognito = settings.incognito,
                catalog = settings.catalog,
                appLock = settings.appLock,
                sources = sources.infos,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(sources = sources.infos),
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setIncognito(enabled: Boolean) {
        viewModelScope.launch { preferences.setIncognito(enabled) }
    }

    fun selectSource(sourceId: String) {
        viewModelScope.launch { preferences.selectSource(sourceId) }
    }

    fun setBaseUrl(baseUrl: String) {
        viewModelScope.launch { preferences.setBaseUrl(baseUrl) }
    }

    /** PBKDF2 runs off the main thread; only the salted hash is persisted. */
    fun setAppLock(type: LockType, secret: String) {
        viewModelScope.launch {
            val credential = withContext(Dispatchers.Default) {
                AppLockHasher.create(type, secret)
            }
            preferences.setAppLock(credential)
            AppLockGuard.unlock()
        }
    }

    fun clearAppLock() {
        viewModelScope.launch {
            preferences.clearAppLock()
            AppLockGuard.enabled = false
            AppLockGuard.unlock()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(ServiceLocator.preferences, ServiceLocator.sourceRegistry)
            }
        }
    }
}
