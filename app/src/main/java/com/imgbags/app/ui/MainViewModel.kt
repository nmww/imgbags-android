package com.imgbags.app.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.imgbags.app.data.ApiException
import com.imgbags.app.data.ImgBagsRepository
import com.imgbags.app.data.TokenStore
import com.imgbags.app.network.AccountUser
import com.imgbags.app.network.ApiClient
import com.imgbags.app.network.ImageItem
import com.imgbags.app.network.Space
import com.imgbags.app.sync.SyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UiState(
    val loading: Boolean = false,
    val loggedIn: Boolean = false,
    val email: String = "",
    val isAdmin: Boolean = false,
    val error: String? = null,
    val spaces: List<Space> = emptyList(),
    val images: List<ImageItem> = emptyList(),
    val totalImages: Int = 0,
    val currentSpace: Space? = null,
    val message: String? = null,
    val shareUrl: String? = null,
    val users: List<AccountUser> = emptyList(),
    val uploadProgress: Int = -1,  // -1 无任务，0..100 进度，100 完成
    val uploadingCount: Int = 0,
    val selectedKeys: Set<String> = emptySet(),  // 多选模式选中的图片 key
    val selectionMode: Boolean = false,          // 是否处于多选模式
    // ---------------- 设置项 ----------------
    val baseUrl: String = "",
    val autoSync: Boolean = false,
    val syncInterval: Int = 60,
    val defaultSpaceId: Long? = null,
    val shareExpireDays: Int = 0,
    val defaultPermission: Int = 1,
    val lastSyncResult: String = "尚未同步过"
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = ImgBagsRepository(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val application = getApplication<Application>()
            // 应用已保存的服务器地址
            val savedUrl = TokenStore.getBaseUrl(application)
            ApiClient.setBaseUrl(savedUrl)

            _state.value = _state.value.copy(
                baseUrl = savedUrl,
                autoSync = TokenStore.isAutoSync(application),
                syncInterval = TokenStore.getSyncInterval(application),
                defaultSpaceId = TokenStore.getDefaultSpace(application)?.toLongOrNull(),
                shareExpireDays = TokenStore.getShareExpire(application),
                defaultPermission = TokenStore.getDefaultPermission(application),
                lastSyncResult = TokenStore.getLastSyncResult(application)
            )

            val token = TokenStore.getToken(application)
            val email = TokenStore.getEmail(application)
            if (!token.isNullOrBlank()) {
                _state.value = _state.value.copy(
                    loggedIn = true,
                    email = email ?: "",
                    isAdmin = (email ?: "").contains("admin")
                )
                refresh()
            }
        }
    }

    fun login(email: String, password: String, remember: Boolean = true) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val token = repo.login(email, password)
                TokenStore.saveToken(getApplication(), token)
                TokenStore.saveEmail(getApplication(), email)
                if (remember) {
                    TokenStore.saveCredentials(getApplication(), email, password)
                } else {
                    TokenStore.clearPassword(getApplication())
                }
                _state.value = _state.value.copy(
                    loggedIn = true, email = email, loading = false,
                    isAdmin = email.contains("admin")
                )
                // 登录成功后恢复相册自动同步调度
                val application = getApplication<Application>()
                if (TokenStore.isAutoSync(application)) {
                    SyncScheduler.schedule(application, _state.value.syncInterval)
                }
                refresh()
            } catch (e: ApiException) {
                _state.value = _state.value.copy(loading = false, error = e.message)
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.message ?: "登录失败")
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            // 保留记住的凭据，仅清 token
            TokenStore.saveToken(getApplication(), "")
            val s = _state.value
            _state.value = UiState(
                email = s.email,
                baseUrl = s.baseUrl,
                autoSync = s.autoSync,
                syncInterval = s.syncInterval,
                defaultSpaceId = s.defaultSpaceId,
                shareExpireDays = s.shareExpireDays,
                defaultPermission = s.defaultPermission,
                lastSyncResult = s.lastSyncResult
            )
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            try {
                val spaces = repo.listSpaces()
                val spaceId = _state.value.currentSpace?.spaceId
                val images = repo.listImages(spaceId, 1)
                _state.value = _state.value.copy(
                    loading = false, spaces = spaces, images = images.items,
                    totalImages = images.total, error = null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.message ?: "刷新失败")
            }
        }
    }

    fun selectSpace(space: Space?) {
        _state.value = _state.value.copy(currentSpace = space)
        viewModelScope.launch {
            try {
                val images = repo.listImages(space?.spaceId, 1)
                _state.value = _state.value.copy(images = images.items, totalImages = images.total)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "加载图片失败")
            }
        }
    }

    fun createSpace(name: String) {
        viewModelScope.launch {
            try {
                repo.createSpace(name)
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "创建空间失败")
            }
        }
    }

    fun deleteSpace(spaceId: Long) {
        viewModelScope.launch {
            try {
                repo.deleteSpace(spaceId)
                _state.value = _state.value.copy(
                    currentSpace = null,
                    message = "空间已删除"
                )
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "删除空间失败")
            }
        }
    }

    /** 批量移动图片到目标空间 */
    fun moveImages(keys: List<String>, targetSpaceId: Long) {
        viewModelScope.launch {
            try {
                repo.moveImages(keys, targetSpaceId)
                _state.value = _state.value.copy(message = "已移动 ${keys.size} 张图片")
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "移动失败")
            }
        }
    }

    /** 批量修改可见性（1=公开，0=私密） */
    fun setPermission(keys: List<String>, permission: Int) {
        viewModelScope.launch {
            try {
                repo.setPermission(keys, permission)
                _state.value = _state.value.copy(
                    message = if (permission == 1) "已设为公开" else "已设为私密"
                )
                refresh()
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "设置失败")
            }
        }
    }

    fun uploadFile(path: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            try {
                val spaceId = _state.value.currentSpace?.spaceId ?: _state.value.defaultSpaceId
                val result = repo.uploadFile(
                    java.io.File(path), spaceId, _state.value.defaultPermission, null
                )
                _state.value = _state.value.copy(
                    loading = false,
                    message = "上传成功：${result.url ?: result.key}"
                )
                val images = repo.listImages(spaceId, 1)
                _state.value = _state.value.copy(images = images.items, totalImages = images.total)
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.message ?: "上传失败")
            }
        }
    }

    /** 批量上传（多选/文件夹整体）。逐张上传，实时反馈进度。 */
    fun uploadFiles(paths: List<String>) {
        if (paths.isEmpty()) return
        viewModelScope.launch {
            val spaceId = _state.value.currentSpace?.spaceId ?: _state.value.defaultSpaceId
            val permission = _state.value.defaultPermission
            val total = paths.size
            var ok = 0
            var fail = 0
            _state.value = _state.value.copy(uploadingCount = total, uploadProgress = 0, message = null)
            paths.forEachIndexed { idx, path ->
                try {
                    repo.uploadFile(java.io.File(path), spaceId, permission, null)
                    ok++
                } catch (e: Exception) {
                    fail++
                }
                _state.value = _state.value.copy(
                    uploadProgress = ((idx + 1) * 100 / total)
                )
            }
            _state.value = _state.value.copy(
                uploadProgress = 100,
                uploadingCount = 0,
                message = "批量上传完成：成功 $ok，失败 $fail"
            )
            // 刷新
            try {
                val images = repo.listImages(spaceId, 1)
                _state.value = _state.value.copy(images = images.items, totalImages = images.total)
            } catch (_: Exception) {}
        }
    }

    fun deleteImages(keys: List<String>) {
        viewModelScope.launch {
            try {
                repo.deleteImages(keys)
                val spaceId = _state.value.currentSpace?.spaceId
                val images = repo.listImages(spaceId, 1)
                _state.value = _state.value.copy(images = images.items, totalImages = images.total)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "删除失败")
            }
        }
    }

    fun createShare(spaceId: Long, expireDays: Int = _state.value.shareExpireDays) {
        viewModelScope.launch {
            try {
                // 先清空旧链接，避免展示残留的上一次分享结果
                _state.value = _state.value.copy(shareUrl = null, error = null)
                val share = repo.createShare(spaceId, expireDays)
                // 后端 share_url 可能因反向代理取错 host 而不完整，用 share_path + 当前 baseUrl 兜底
                val url = share.shareUrl?.takeIf { it.startsWith("http") }
                    ?: share.sharePath?.let { path ->
                        val base = _state.value.baseUrl.trim().trimEnd('/')
                        val site = if (base.contains("/app-api.php")) {
                            base.substringBefore("/app-api.php")
                        } else base
                        site + path
                    }
                _state.value = _state.value.copy(
                    shareUrl = url,
                    message = if (url.isNullOrBlank()) "分享创建成功，但未返回链接" else "分享链接已生成"
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(shareUrl = null, error = e.message ?: "创建分享失败")
            }
        }
    }

    /** 单图/选中的图片分享：生成一个只包含这些图片的适配手机端分享页链接 */
    fun createImageShare(keys: List<String>) {
        if (keys.isEmpty()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(shareUrl = null, error = null)
            try {
                val share = repo.createShareByKeys(keys, _state.value.shareExpireDays)
                val url = share.shareUrl?.takeIf { it.startsWith("http") }
                    ?: share.sharePath?.let { path ->
                        val base = _state.value.baseUrl.trim().trimEnd('/')
                        val site = if (base.contains("/app-api.php")) base.substringBefore("/app-api.php") else base
                        site + path
                    }
                _state.value = _state.value.copy(
                    shareUrl = url,
                    message = if (url.isNullOrBlank()) "分享创建成功，但未返回链接" else "图片分享链接已生成"
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(shareUrl = null, error = e.message ?: "创建图片分享失败")
            }
        }
    }

    /** 打开分享对话框前调用：重置 shareUrl，避免残留上次结果 */
    fun resetShare() {
        _state.value = _state.value.copy(shareUrl = null, error = null)
    }

    /* ---------------- 管理员 ---------------- */

    fun loadUsers(adminPassword: String) {
        viewModelScope.launch {
            try {
                val email = _state.value.email
                val users = repo.listUsers(email, adminPassword)
                _state.value = _state.value.copy(users = users.items)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "加载用户失败")
            }
        }
    }

    fun createUser(adminPassword: String, newEmail: String, newPassword: String, newName: String) {
        viewModelScope.launch {
            try {
                val email = _state.value.email
                repo.register(email, adminPassword, newEmail, newPassword, newName)
                _state.value = _state.value.copy(message = "账号 $newEmail 已创建")
                loadUsers(adminPassword)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "创建账号失败")
            }
        }
    }

    fun deleteUser(adminPassword: String, targetEmail: String) {
        viewModelScope.launch {
            try {
                val email = _state.value.email
                repo.deleteUser(email, adminPassword, targetEmail)
                _state.value = _state.value.copy(message = "账号 $targetEmail 已删除")
                loadUsers(adminPassword)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "删除账号失败")
            }
        }
    }

    /* ---------------- 设置项管理 ---------------- */

    /** 修改服务器地址（自动补全 app-api.php 路径） */
    fun updateBaseUrl(input: String) {
        viewModelScope.launch {
            var clean = input.trim()
            if (clean.isEmpty()) {
                _state.value = _state.value.copy(error = "服务器地址不能为空")
                return@launch
            }
            if (!clean.contains("app-api.php")) {
                clean = clean.trimEnd('/') + "/app-api.php/"
            }
            if (!clean.endsWith("/")) {
                clean += "/"
            }
            TokenStore.saveBaseUrl(getApplication(), clean)
            ApiClient.setBaseUrl(clean)
            _state.value = _state.value.copy(baseUrl = clean, message = "服务器地址已更新")
            refresh()
        }
    }

    /** 打开设置页时刷新同步状态 */
    fun refreshSyncStatus() {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                lastSyncResult = TokenStore.getLastSyncResult(getApplication())
            )
        }
    }

    /** 开关相册自动同步 */
    fun setAutoSync(enabled: Boolean) {
        viewModelScope.launch {
            val application = getApplication<Application>()
            TokenStore.setAutoSync(application, enabled)
            if (enabled) {
                SyncScheduler.schedule(application, _state.value.syncInterval)
                _state.value = _state.value.copy(
                    autoSync = true,
                    message = "自动同步已开启，将按设定间隔上传新照片"
                )
            } else {
                SyncScheduler.cancel(application)
                _state.value = _state.value.copy(autoSync = false, message = "自动同步已关闭")
            }
        }
    }

    /** 自动同步间隔（分钟，最小 15） */
    fun setSyncInterval(minutes: Int) {
        viewModelScope.launch {
            val application = getApplication<Application>()
            val safe = minutes.coerceAtLeast(15)
            TokenStore.setSyncInterval(application, safe)
            _state.value = _state.value.copy(syncInterval = safe)
            if (_state.value.autoSync) {
                SyncScheduler.schedule(application, safe)
            }
            _state.value = _state.value.copy(message = "同步间隔已设为 $safe 分钟")
        }
    }

    /** 默认上传空间（null = 根目录） */
    fun setDefaultSpace(spaceId: Long?) {
        viewModelScope.launch {
            TokenStore.saveDefaultSpace(getApplication(), spaceId?.toString() ?: "")
            _state.value = _state.value.copy(
                defaultSpaceId = spaceId,
                message = if (spaceId == null) "默认上传到根目录" else "默认上传空间已更新"
            )
        }
    }

    /** 分享链接有效期（天，0 = 永久） */
    fun setShareExpire(days: Int) {
        viewModelScope.launch {
            TokenStore.setShareExpire(getApplication(), days)
            _state.value = _state.value.copy(
                shareExpireDays = days,
                message = if (days > 0) "分享链接有效期 $days 天" else "分享链接永久有效"
            )
        }
    }

    /** 新上传图片的默认可见性（1 = 公开，0 = 私密） */
    fun setDefaultPermission(permission: Int) {
        viewModelScope.launch {
            TokenStore.setDefaultPermission(getApplication(), permission)
            _state.value = _state.value.copy(
                defaultPermission = permission,
                message = if (permission == 1) "新上传图片默认公开" else "新上传图片默认私密"
            )
        }
    }

    /** 立即触发一次相册同步 */
    fun syncNow() {
        val application = getApplication<Application>()
        SyncScheduler.syncNow(application)
        _state.value = _state.value.copy(message = "已开始同步手机相册，请稍候…")
        // WorkManager 异步执行，延迟拉取同步结果回填设置页（否则用户看不到任何反馈）
        viewModelScope.launch {
            kotlinx.coroutines.delay(4000)
            _state.value = _state.value.copy(
                lastSyncResult = TokenStore.getLastSyncResult(application)
            )
        }
    }

    fun clearMessage() {
        // 只清提示，绝不清 shareUrl：Toast 展示时会调用本方法，
        // 之前顺手清空 shareUrl 导致分享链接刚生成就被抹掉，对话框永远显示不出链接。
        _state.value = _state.value.copy(message = null, error = null)
    }

    /** 关闭分享对话框时显式清空链接 */
    fun clearShareUrl() {
        _state.value = _state.value.copy(shareUrl = null)
    }

    /* ---------------- 多选管理 ---------------- */

    fun toggleSelect(key: String) {
        val cur = _state.value.selectedKeys
        val next = if (key in cur) cur - key else cur + key
        _state.value = _state.value.copy(
            selectedKeys = next,
            selectionMode = next.isNotEmpty()
        )
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selectedKeys = emptySet(), selectionMode = false)
    }

    fun selectAll() {
        val all = _state.value.images.map { it.key }.toSet()
        _state.value = _state.value.copy(selectedKeys = all, selectionMode = all.isNotEmpty())
    }

    fun deleteSelected() {
        val keys = _state.value.selectedKeys.toList()
        if (keys.isEmpty()) return
        viewModelScope.launch {
            try {
                repo.deleteImages(keys)
                clearSelection()
                val spaceId = _state.value.currentSpace?.spaceId
                val images = repo.listImages(spaceId, 1)
                _state.value = _state.value.copy(images = images.items, totalImages = images.total)
                _state.value = _state.value.copy(message = "已删除 ${keys.size} 张图片")
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "删除失败")
            }
        }
    }
}
