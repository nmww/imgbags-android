package com.imgbags.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "imgbags")

/** 本地持久化：token、用户邮箱、站点地址、自动上传开关 */
object TokenStore {

    private val KEY_TOKEN = stringPreferencesKey("token")
    private val KEY_EMAIL = stringPreferencesKey("email")
    private val KEY_BASE_URL = stringPreferencesKey("base_url")
    private val KEY_AUTO_UPLOAD = stringPreferencesKey("auto_upload")
    private val KEY_DEFAULT_SPACE = stringPreferencesKey("default_space")

    suspend fun saveToken(context: Context, token: String) {
        context.dataStore.edit { it[KEY_TOKEN] = token }
    }

    suspend fun getToken(context: Context): String? {
        return context.dataStore.data.first()[KEY_TOKEN]
    }

    suspend fun saveEmail(context: Context, email: String) {
        context.dataStore.edit { it[KEY_EMAIL] = email }
    }

    suspend fun getEmail(context: Context): String? {
        return context.dataStore.data.first()[KEY_EMAIL]
    }

    suspend fun saveBaseUrl(context: Context, url: String) {
        context.dataStore.edit { it[KEY_BASE_URL] = url }
    }

    suspend fun getBaseUrl(context: Context): String {
        return context.dataStore.data.first()[KEY_BASE_URL]
            ?: "https://sanxiabanban-imgbags.ms.show/app-api.php/"
    }

    suspend fun setAutoUpload(context: Context, enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_UPLOAD] = enabled.toString() }
    }

    suspend fun isAutoUpload(context: Context): Boolean {
        return context.dataStore.data.first()[KEY_AUTO_UPLOAD]?.toBoolean() ?: false
    }

    suspend fun saveDefaultSpace(context: Context, spaceId: String) {
        context.dataStore.edit { it[KEY_DEFAULT_SPACE] = spaceId }
    }

    suspend fun getDefaultSpace(context: Context): String? {
        return context.dataStore.data.first()[KEY_DEFAULT_SPACE]
    }

    suspend fun clear(context: Context) {
        context.dataStore.edit { it.clear() }
    }
}
