package com.kurumi.hentai.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kurumi.hentai.data.source.SourceIds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.hentaiDataStore: DataStore<Preferences> by preferencesDataStore(name = "hentai_prefs")

private val AgeVerifiedKey = booleanPreferencesKey("age_verified")

/**
 * DataStore reports an absent flag as `null`. Treating that as "still loading" once left
 * fresh installs on a blank screen, so absence means "not confirmed yet".
 */
internal fun ageVerifiedFrom(preferences: Preferences): Boolean =
    preferences[AgeVerifiedKey] ?: false

/** Appearance preference. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** Which catalogue source to use, plus any user-supplied endpoint. */
data class CatalogConfig(
    val sourceId: String,
    val baseUrl: String = "",
) {
    companion object {
        val Default: CatalogConfig = CatalogConfig(sourceId = SourceIds.HENTAI_TV)
    }
}

interface CatalogConfigProvider {
    suspend fun current(): CatalogConfig
}

/** Everything the user can change in Settings. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val incognito: Boolean = false,
    val catalog: CatalogConfig = CatalogConfig.Default,
    val appLock: AppLockCredential = AppLockCredential.None,
)

/** Small DataStore wrapper: age gate, appearance, privacy and source selection. */
class UserPreferences(private val context: Context) : CatalogConfigProvider {

    private object Keys {
        val SourceId = stringPreferencesKey("source_id")
        val BaseUrl = stringPreferencesKey("api_base_url")
        val ThemeMode = stringPreferencesKey("theme_mode")
        val Incognito = booleanPreferencesKey("incognito")
        val LockType = stringPreferencesKey("app_lock_type")
        val LockSalt = stringPreferencesKey("app_lock_salt")
        val LockHash = stringPreferencesKey("app_lock_hash")

        /** Written by the older three-mode build; read once so upgrades keep the choice. */
        val LegacyMode = stringPreferencesKey("source_mode")
    }

    /** A corrupt preferences file falls back to defaults instead of blocking startup. */
    private val preferences: Flow<Preferences> = context.hentaiDataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val ageVerified: Flow<Boolean?> = preferences.map(::ageVerifiedFrom)

    val settings: Flow<AppSettings> = preferences.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.ThemeMode].toThemeMode(),
            incognito = prefs[Keys.Incognito] ?: false,
            catalog = CatalogConfig(
                sourceId = prefs[Keys.SourceId]
                    ?: prefs[Keys.LegacyMode].toLegacySourceId()
                    ?: CatalogConfig.Default.sourceId,
                baseUrl = prefs[Keys.BaseUrl].orEmpty(),
            ),
            appLock = AppLockCredential(
                type = prefs[Keys.LockType].toLockType(),
                salt = prefs[Keys.LockSalt].orEmpty(),
                hash = prefs[Keys.LockHash].orEmpty(),
            ),
        )
    }

    suspend fun setAgeVerified() {
        context.hentaiDataStore.edit { it[AgeVerifiedKey] = true }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.hentaiDataStore.edit { it[Keys.ThemeMode] = mode.name }
    }

    suspend fun setIncognito(enabled: Boolean) {
        context.hentaiDataStore.edit { it[Keys.Incognito] = enabled }
    }

    /** Persists only the salted hash; the PIN or pattern never reaches disk. */
    suspend fun setAppLock(credential: AppLockCredential) {
        context.hentaiDataStore.edit { prefs ->
            prefs[Keys.LockType] = credential.type.name
            prefs[Keys.LockSalt] = credential.salt
            prefs[Keys.LockHash] = credential.hash
        }
    }

    suspend fun clearAppLock() {
        context.hentaiDataStore.edit { prefs ->
            prefs.remove(Keys.LockType)
            prefs.remove(Keys.LockSalt)
            prefs.remove(Keys.LockHash)
        }
    }

    suspend fun selectSource(sourceId: String) {
        context.hentaiDataStore.edit { it[Keys.SourceId] = sourceId }
    }

    suspend fun setBaseUrl(baseUrl: String) {
        context.hentaiDataStore.edit { it[Keys.BaseUrl] = baseUrl.trim() }
    }

    /** Read on every history write; incognito never touches the database. */
    suspend fun isIncognito(): Boolean = settings.first().incognito

    override suspend fun current(): CatalogConfig = settings.first().catalog
}

private fun String?.toLockType(): LockType =
    this?.let { raw -> runCatching { LockType.valueOf(raw) }.getOrNull() } ?: LockType.NONE

private fun String?.toThemeMode(): ThemeMode =
    this?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() } ?: ThemeMode.SYSTEM

private fun String?.toLegacySourceId(): String? = when (this) {
    "SITE", "DEMO", "API" -> SourceIds.HENTAI_TV
    else -> null
}
