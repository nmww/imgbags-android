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
    private val KEY_PASSWORD = stringPreferencesKey("password")
    private val KEY_REMEMBER = stringPreferencesKey("remember")
    private val KEY_BASE_URL = stringPreferencesKey("base_url")
    private val KEY_AUTO_UPLOAD = stringPreferencesKey("auto_upload")
    private val KEY_DEFAULT_SPACE = stringPreferencesKey("default_space")
    private val KEY_AUTO_SYNC = stringPreferencesKey("auto_sync")
    private val KEY_SYNC_INTERVAL = stringPreferencesKey("sync_interval")
    private val KEY_LAST_SYNC = stringPreferencesKey("last_sync")
    private val KEY_SHARE_EXPIRE = stringPreferencesKey("share_expire")
    private val KEY_DEFAULT_PERMISSION = stringPreferencesKey("default_permission")
    private val KEY_LAST_SYNC_RESULT = stringPreferencesKey("last_sync_result")
    private val KEY_LAST_SYNC_AT = stringPreferencesKey("last_sync_at")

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

    /** 记住密码：存储密码明文（仅本机 DataStore，便于自动登录）。 */
    suspend fun saveCredentials(context: Context, email: String, password: String) {
        context.dataStore.edit {
            it[KEY_EMAIL] = email
            it[KEY_PASSWORD] = password
            it[KEY_REMEMBER] = "true"
        }
    }

    suspend fun getRememberedPassword(context: Context): String? {
        return context.dataStore.data.first()[KEY_PASSWORD]
    }

    suspend fun isRemembered(context: Context): Boolean {
        return context.dataStore.data.first()[KEY_REMEMBER]?.toBoolean() ?: false
    }

    suspend fun clearPassword(context: Context) {
        context.dataStore.edit {
            it.remove(KEY_PASSWORD)
            it[KEY_REMEMBER] = "false"
        }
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

    /* ------------------------- 自动同步（相册文件夹） ------------------------- */

    /** 自动同步开关：定期扫描手机相册，把新照片上传到云端空间 */
    suspend fun setAutoSync(context: Context, enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_SYNC] = enabled.toString() }
    }

    suspend fun isAutoSync(context: Context): Boolean {
        return context.dataStore.data.first()[KEY_AUTO_SYNC]?.toBoolean() ?: false
    }

    /** 同步间隔（分钟），最小 15（WorkManager 限制） */
    suspend fun setSyncInterval(context: Context, minutes: Int) {
        context.dataStore.edit { it[KEY_SYNC_INTERVAL] = minutes.coerceAtLeast(15).toString() }
    }

    suspend fun getSyncInterval(context: Context): Int {
        return context.dataStore.data.first()[KEY_SYNC_INTERVAL]?.toIntOrNull() ?: 60
    }

    /** 上次同步到的 MediaStore date_added 时间戳（秒），用于增量 */
    suspend fun setLastSync(context: Context, timestampSeconds: Long) {
        context.dataStore.edit { it[KEY_LAST_SYNC] = timestampSeconds.toString() }
    }

    suspend fun getLastSync(context: Context): Long {
        return context.dataStore.data.first()[KEY_LAST_SYNC]?.toLongOrNull() ?: 0L
    }

    /* ------------------------------- 其它设置 ------------------------------- */

    /** 分享链接有效期（天），0 = 永久 */
    suspend fun setShareExpire(context: Context, days: Int) {
        context.dataStore.edit { it[KEY_SHARE_EXPIRE] = days.coerceAtLeast(0).toString() }
    }

    suspend fun getShareExpire(context: Context): Int {
        return context.dataStore.data.first()[KEY_SHARE_EXPIRE]?.toIntOrNull() ?: 0
    }

    /** 上传图片的默认可见性：1 = 公开，0 = 私密 */
    suspend fun setDefaultPermission(context: Context, permission: Int) {
        context.dataStore.edit { it[KEY_DEFAULT_PERMISSION] = permission.toString() }
    }

    suspend fun getDefaultPermission(context: Context): Int {
        return context.dataStore.data.first()[KEY_DEFAULT_PERMISSION]?.toIntOrNull() ?: 1
    }

    /** 最近一次同步结果描述（供设置页展示，解决"点了没反应"看不到反馈的问题） */
    suspend fun setLastSyncResult(context: Context, text: String) {
        context.dataStore.edit {
            it[KEY_LAST_SYNC_RESULT] = text
            it[KEY_LAST_SYNC_AT] = System.currentTimeMillis().toString()
        }
    }

    suspend fun getLastSyncResult(context: Context): String {
        return context.dataStore.data.first()[KEY_LAST_SYNC_RESULT] ?: "尚未同步过"
    }

    suspend fun clear(context: Context) {
        context.dataStore.edit { it.clear() }
    }
}
