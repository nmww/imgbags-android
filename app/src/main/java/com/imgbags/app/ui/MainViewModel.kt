package com.imgbags.app.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.imgbags.app.data.ApiException
import com.imgbags.app.data.ImgBagsRepository
import com.imgbags.app.data.TokenStore
import com.imgbags.app.network.AccountUser
import com.imgbags.app.network.ImageItem
import com.imgbags.app.network.Space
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
    val selectionMode: Boolean = false           // 是否处于多选模式
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = ImgBagsRepository(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val token = TokenStore.getToken(getApplication())
            val email = TokenStore.getEmail(getApplication())
            if (token != null) {
                _state.value = _state.value.copy(
                    loggedIn = true,
                    email = email ?: "",
                    isAdmin = (email ?: "").contains("admin") || (email ?: "") == ""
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
            _state.value = UiState(email = _state.value.email)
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
                val spaceId = _state.value.currentSpace?.spaceId
                val result = repo.uploadFile(java.io.File(path), spaceId, 1, null)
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
            val spaceId = _state.value.currentSpace?.spaceId
            val total = paths.size
            var ok = 0
            var fail = 0
            _state.value = _state.value.copy(uploadingCount = total, uploadProgress = 0, message = null)
            paths.forEachIndexed { idx, path ->
                try {
                    repo.uploadFile(java.io.File(path), spaceId, 1, null)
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

    fun createShare(spaceId: Long) {
        viewModelScope.launch {
            try {
                // 先清空旧链接，避免展示残留的上一次分享结果
                _state.value = _state.value.copy(shareUrl = null, error = null)
                val share = repo.createShare(spaceId)
                val url = share.shareUrl
                _state.value = _state.value.copy(
                    shareUrl = url,
                    message = if (url.isNullOrBlank()) "分享创建成功，但未返回链接" else "分享链接已生成"
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(shareUrl = null, error = e.message ?: "创建分享失败")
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

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, shareUrl = null, error = null)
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
