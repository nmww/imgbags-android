package com.imgbags.app.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.imgbags.app.data.ApiException
import com.imgbags.app.data.ImgBagsRepository
import com.imgbags.app.data.TokenStore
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
    val error: String? = null,
    val spaces: List<Space> = emptyList(),
    val images: List<ImageItem> = emptyList(),
    val totalImages: Int = 0,
    val currentSpace: Space? = null,
    val message: String? = null,
    val shareUrl: String? = null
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
                _state.value = _state.value.copy(loggedIn = true, email = email ?: "")
                refresh()
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val token = repo.login(email, password)
                TokenStore.saveToken(getApplication(), token)
                TokenStore.saveEmail(getApplication(), email)
                _state.value = _state.value.copy(loggedIn = true, email = email, loading = false)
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
            TokenStore.clear(getApplication())
            _state.value = UiState()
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
                // 刷新当前空间图片
                val images = repo.listImages(spaceId, 1)
                _state.value = _state.value.copy(images = images.items, totalImages = images.total)
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.message ?: "上传失败")
            }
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
                val share = repo.createShare(spaceId)
                _state.value = _state.value.copy(shareUrl = share.shareUrl, message = "分享链接已生成")
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "创建分享失败")
            }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, shareUrl = null, error = null)
    }
}
