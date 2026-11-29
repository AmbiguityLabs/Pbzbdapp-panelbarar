package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.CryptoManager
import com.example.ui.localization.AppLang
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "panel_bazaar_prefs")

class PrefsDataStore(private val context: Context) {

    companion object {
        private val KEY_USER_ID = stringPreferencesKey("pb_user_id_enc")
        private val KEY_ACCESS_TOKEN = stringPreferencesKey("pb_access_token_enc")
        private val KEY_REFRESH_TOKEN = stringPreferencesKey("pb_refresh_token_enc")
        private val KEY_DARK_THEME = booleanPreferencesKey("pb_dark_theme")
        private val KEY_LANG = stringPreferencesKey("pb_lang")
    }

    val currentUserId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER_ID]?.let { CryptoManager.decrypt(it) }
    }
    val accessToken: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_ACCESS_TOKEN]?.let { CryptoManager.decrypt(it) }
    }
    val refreshToken: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_REFRESH_TOKEN]?.let { CryptoManager.decrypt(it) }
    }

    val isDarkTheme: Flow<Boolean> = context.dataStore.data.map { prefs -> prefs[KEY_DARK_THEME] ?: true }
    val language: Flow<AppLang> = context.dataStore.data.map { prefs ->
        if (prefs[KEY_LANG] == "EN") AppLang.EN else AppLang.BN
    }

    suspend fun getAccessTokenOnce(): String? = accessToken.first()
    suspend fun getRefreshTokenOnce(): String? = refreshToken.first()
    suspend fun getCurrentUserIdOnce(): String? = currentUserId.first()

    suspend fun setSession(userId: String?, accessToken: String?, refreshToken: String?) {
        context.dataStore.edit { prefs ->
            if (userId.isNullOrBlank()) prefs.remove(KEY_USER_ID)
            else prefs[KEY_USER_ID] = CryptoManager.encrypt(userId)

            if (accessToken.isNullOrBlank()) prefs.remove(KEY_ACCESS_TOKEN)
            else prefs[KEY_ACCESS_TOKEN] = CryptoManager.encrypt(accessToken)

            if (refreshToken.isNullOrBlank()) prefs.remove(KEY_REFRESH_TOKEN)
            else prefs[KEY_REFRESH_TOKEN] = CryptoManager.encrypt(refreshToken)
        }
    }

    suspend fun setCurrentUserId(userId: String?) {
        context.dataStore.edit { prefs ->
            if (userId.isNullOrBlank()) prefs.remove(KEY_USER_ID)
            else prefs[KEY_USER_ID] = CryptoManager.encrypt(userId)
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_DARK_THEME] = isDark }
    }

    suspend fun setLanguage(lang: AppLang) {
        context.dataStore.edit { prefs -> prefs[KEY_LANG] = lang.name }
    }
}
