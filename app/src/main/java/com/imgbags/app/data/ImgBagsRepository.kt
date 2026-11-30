package com.imgbags.app.data

import android.content.Context
import com.google.gson.JsonObject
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
    suspend fun health(): JsonObject {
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

    suspend fun deleteSpace(spaceId: Long) {
        requireOk(api.deleteSpace(token(), mapOf("space_id" to spaceId.toString())))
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
        val body = JsonObject()
        body.addProperty("action", "delete")
        val arr = com.google.gson.JsonArray()
        keys.forEach { arr.add(it) }
        body.add("keys", arr)
        return requireOk(api.batch(token(), body))
    }

    /** 移动图片到空间 */
    suspend fun moveImages(keys: List<String>, spaceId: Long): BatchResult {
        val body = JsonObject()
        body.addProperty("action", "move")
        val arr = com.google.gson.JsonArray()
        keys.forEach { arr.add(it) }
        body.add("keys", arr)
        body.addProperty("space_id", spaceId)
        return requireOk(api.batch(token(), body))
    }

    /** 修改可见性 */
    suspend fun setPermission(keys: List<String>, permission: Int): BatchResult {
        val body = JsonObject()
        body.addProperty("action", "permission")
        val arr = com.google.gson.JsonArray()
        keys.forEach { arr.add(it) }
        body.add("keys", arr)
        body.addProperty("permission", permission)
        return requireOk(api.batch(token(), body))
    }

    /** 创建相册分享 */
    suspend fun createShare(spaceId: Long, expireDays: Int = 0): ShareResult {
        val body = JsonObject()
        body.addProperty("space_id", spaceId)
        if (expireDays > 0) body.addProperty("expire_days", expireDays)
        return requireOk(api.createShare(token(), body))
    }

    /** 按图片 key 创建分享（单图/多图，space_id=0 表示在所有相册里按 key 过滤） */
    suspend fun createShareByKeys(keys: List<String>, expireDays: Int = 0): ShareResult {
        val body = JsonObject()
        body.addProperty("space_id", 0)
        val arr = com.google.gson.JsonArray()
        keys.forEach { arr.add(it) }
        body.add("keys", arr)
        if (expireDays > 0) body.addProperty("expire_days", expireDays)
        return requireOk(api.createShare(token(), body))
    }

    /* ---------------- 管理员能力 ---------------- */

    /** 列出全部用户 */
    suspend fun listUsers(adminEmail: String, adminPassword: String): UserListResult {
        return requireOk(api.listUsers(adminEmail, adminPassword))
    }

    /** 删除指定用户（按 email 或 id） */
    suspend fun deleteUser(adminEmail: String, adminPassword: String, email: String): BatchResult {
        return requireOk(
            api.deleteUser(adminEmail, adminPassword, mapOf("email" to email))
        )
    }
}
