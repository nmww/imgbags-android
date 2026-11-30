package com.imgbags.app.network

import com.google.gson.annotations.SerializedName

/** 统一响应包裹 */
data class ApiResponse<T>(
    val ok: Boolean,
    val version: String? = null,
    val data: T? = null,
    val error: ApiError? = null
)

data class ApiError(
    val code: String? = null,
    val message: String? = null
)

/** 创建用户返回 */
data class UserResult(
    val email: String? = null,
    val token: String? = null,
    @SerializedName("user_id") val userId: Long? = null,
    val name: String? = null
)

/** 换 token 返回 */
data class TokenResult(
    val token: String? = null
)

/** 空间（相册） */
data class Space(
    @SerializedName("space_id") val spaceId: Long,
    val name: String,
    @SerializedName("image_num") val imageNum: Int? = null
)

/** 空间列表 */
data class SpaceList(
    val items: List<Space> = emptyList(),
    val total: Int = 0
)

/** 图片 */
data class ImageItem(
    val key: String,
    val url: String? = null,
    @SerializedName("thumbnail_url") val thumbnailUrl: String? = null,
    val markdown: String? = null,
    val name: String? = null,
    @SerializedName("origin_name") val originName: String? = null,
    val size: Double? = null,
    val mimetype: String? = null,
    val width: Double? = null,
    val height: Double? = null,
    val note: String? = null,
    val date: String? = null
)

/** 图片列表 */
data class ImageList(
    val items: List<ImageItem> = emptyList(),
    val urls: List<String> = emptyList(),
    val page: Int = 1,
    @SerializedName("per_page") val perPage: Int = 40,
    val total: Int = 0,
    @SerializedName("last_page") val lastPage: Int = 1
)

/** 上传结果 */
data class UploadResult(
    val key: String? = null,
    val url: String? = null,
    @SerializedName("thumbnail_url") val thumbnailUrl: String? = null,
    val markdown: String? = null,
    @SerializedName("space_id") val spaceId: Double? = null,
    val name: String? = null,
    @SerializedName("origin_name") val originName: String? = null,
    val size: Double? = null,
    val width: Double? = null,
    val height: Double? = null
)

/** 分享结果 */
data class ShareResult(
    @SerializedName("share_token") val shareToken: String? = null,
    @SerializedName("share_url") val shareUrl: String? = null,
    @SerializedName("share_path") val sharePath: String? = null,
    @SerializedName("space_id") val spaceId: Long? = null,
    @SerializedName("space_name") val spaceName: String? = null,
    @SerializedName("image_count") val imageCount: Int? = null,
    @SerializedName("expire_at") val expireAt: String? = null
)

/** 批量操作结果 */
data class BatchResult(
    val success: Int? = null,
    val results: List<BatchItemResult>? = null
)

data class BatchItemResult(
    val key: String? = null,
    val ok: Boolean = false,
    val message: String? = null
)

/** 用户账号（管理员视角） */
data class AccountUser(
    val id: Long? = null,
    val email: String? = null,
    val name: String? = null,
    @SerializedName("is_admin") val isAdmin: Boolean = false,
    @SerializedName("created_at") val createdAt: String? = null
)

/** 用户列表 */
data class UserListResult(
    val items: List<AccountUser> = emptyList(),
    val total: Int = 0
)
