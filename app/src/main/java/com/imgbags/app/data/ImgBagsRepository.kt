package com.imgbags.app.data

import android.content.Context
import com.imgbags.app.network.*
import kotlinx.coroutines.flow.first
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

/** 统一异常：带 code 与 message，便于 UI 展示 */
class ApiException(val code: String, override val message: String) : Exception(message)

class ImgBagsRepository(private val context: Context) {

    private val api get() = ApiClient.api()

    private fun token(): String {
        return runCatching {
            kotlinx.coroutines.runBlocking { TokenStore.getToken(context) }
        }.getOrNull() ?: ""
    }

    private fun <T> requireOk(resp: ApiResponse<T>): T {
        if (!resp.ok || resp.data == null) {
            throw ApiException(
                resp.error?.code ?: "unknown",
                resp.error?.message ?: "请求失败"
            )
        }
        return resp.data
    }

    /** 健康检查 */
    suspend fun health(): Map<String, Any> {
        return requireOk(api.health())
    }

    /** 注册（需管理员凭据）—— 大多数 App 场景用「登录/换token」即可，注册需管理员 */
    suspend fun register(
        adminEmail: String, adminPassword: String,
        email: String, password: String, name: String
    ): UserResult {
        val resp = api.createUser(
            adminEmail, adminPassword,
            mapOf("email" to email, "password" to password, "name" to name)
        )
        return requireOk(resp)
    }

    /** 登录：用邮箱+密码换 token */
    suspend fun login(email: String, password: String): String {
        val resp = api.getToken(mapOf("email" to email, "password" to password))
        val data = requireOk(resp)
        return data.token ?: throw ApiException("no_token", "未返回 token")
    }

    suspend fun createSpace(name: String): Space {
        return requireOk(api.createSpace(token(), mapOf("name" to name)))
    }

    suspend fun listSpaces(): List<Space> {
        return requireOk(api.listSpaces(token())).items
    }

    suspend fun listImages(spaceId: Long? = null, page: Int = 1, keyword: String? = null): ImageList {
        return requireOk(api.listImages(token(), spaceId, page, 40, keyword))
    }

    /** 上传本地图片文件 */
    suspend fun uploadFile(file: File, spaceId: Long?, permission: Int, note: String?): UploadResult {
        val body = file.asRequestBody("image/*".toMediaType())
        val part = MultipartBody.Part.createFormData("file", file.name, body)
        val spacePart = spaceId?.toString()?.toRequestBody("text/plain".toMediaType())
        val permPart = permission.toString().toRequestBody("text/plain".toMediaType())
        val notePart = note?.toRequestBody("text/plain".toMediaType())
        return requireOk(api.upload(token(), part, spacePart, permPart, notePart))
    }

    /** 删除图片 */
    suspend fun deleteImages(keys: List<String>): BatchResult {
        return requireOk(api.batch(token(), mapOf("action" to "delete", "keys" to keys)))
    }

    /** 移动图片到空间 */
    suspend fun moveImages(keys: List<String>, spaceId: Long): BatchResult {
        return requireOk(
            api.batch(token(), mapOf("action" to "move", "keys" to keys, "space_id" to spaceId))
        )
    }

    /** 修改可见性 */
    suspend fun setPermission(keys: List<String>, permission: Int): BatchResult {
        return requireOk(
            api.batch(token(), mapOf("action" to "permission", "keys" to keys, "permission" to permission))
        )
    }

    /** 创建相册分享 */
    suspend fun createShare(spaceId: Long, expireDays: Int = 0): ShareResult {
        val body = mutableMapOf<String, Any>("space_id" to spaceId)
        if (expireDays > 0) body["expire_days"] = expireDays
        return requireOk(api.createShare(token(), body))
    }
}
