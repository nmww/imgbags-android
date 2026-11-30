package com.imgbags.app.network

import com.google.gson.JsonObject
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

/** ImgBags App API 接口定义（对接 app-api.php） */
interface ImgBagsApi {

    @GET("health")
    suspend fun health(): ApiResponse<JsonObject>

    /** 创建用户（需管理员凭据） */
    @POST("users")
    suspend fun createUser(
        @Header("X-Admin-Email") adminEmail: String,
        @Header("X-Admin-Password") adminPassword: String,
        @Body body: Map<String, String>
    ): ApiResponse<UserResult>

    /** 换 token（邮箱+密码） */
    @POST("users/token")
    suspend fun getToken(
        @Body body: Map<String, String>
    ): ApiResponse<TokenResult>

    /** 创建空间 */
    @POST("spaces")
    suspend fun createSpace(
        @Header("X-Lsky-Token") token: String,
        @Body body: Map<String, String>
    ): ApiResponse<Space>

    /** 删除空间 */
    @POST("spaces/delete")
    suspend fun deleteSpace(
        @Header("X-Lsky-Token") token: String,
        @Body body: Map<String, String>
    ): ApiResponse<JsonObject>

    /** 空间列表 */
    @GET("spaces")
    suspend fun listSpaces(
        @Header("X-Lsky-Token") token: String,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 100
    ): ApiResponse<SpaceList>

    /** 图片列表 */
    @GET("images")
    suspend fun listImages(
        @Header("X-Lsky-Token") token: String,
        @Query("space_id") spaceId: Long? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 40,
        @Query("keyword") keyword: String? = null
    ): ApiResponse<ImageList>

    /** 上传图片（multipart） */
    @Multipart
    @POST("upload")
    suspend fun upload(
        @Header("X-Lsky-Token") token: String,
        @Part file: MultipartBody.Part,
        @Part("space_id") spaceId: RequestBody?,
        @Part("permission") permission: RequestBody?,
        @Part("note") note: RequestBody?
    ): ApiResponse<UploadResult>

    /** 批量操作（JsonObject 避免 Map<String,Any> 泛型序列化崩溃） */
    @POST("images/batch")
    suspend fun batch(
        @Header("X-Lsky-Token") token: String,
        @Body body: JsonObject
    ): ApiResponse<BatchResult>

    /** 创建相册分享 */
    @POST("share/create")
    suspend fun createShare(
        @Header("X-Lsky-Token") token: String,
        @Body body: JsonObject
    ): ApiResponse<ShareResult>

    /** 管理员：列出用户 */
    @GET("admin/users")
    suspend fun listUsers(
        @Header("X-Admin-Email") adminEmail: String,
        @Header("X-Admin-Password") adminPassword: String
    ): ApiResponse<UserListResult>

    /** 管理员：删除用户 */
    @POST("admin/users/delete")
    suspend fun deleteUser(
        @Header("X-Admin-Email") adminEmail: String,
        @Header("X-Admin-Password") adminPassword: String,
        @Body body: Map<String, String>
    ): ApiResponse<BatchResult>
}
