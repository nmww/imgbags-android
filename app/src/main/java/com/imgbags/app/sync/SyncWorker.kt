package com.imgbags.app.sync

import android.content.Context
import android.provider.MediaStore
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.imgbags.app.data.ImgBagsRepository
import com.imgbags.app.data.TokenStore
import java.io.File

/**
 * 相册自动同步任务。
 *
 * 增量扫描 MediaStore 中 date_added 大于"上次同步时间"的图片，
 * 逐张上传到指定云端空间；note 记录手机上的相对文件夹（如 DCIM/Camera），
 * 便于在云端按来源文件夹区分。
 */
class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext

        val token = TokenStore.getToken(app)
        if (token.isNullOrBlank()) {
            return Result.success() // 未登录，跳过
        }

        val lastSync = TokenStore.getLastSync(app)
        val targetSpace = TokenStore.getDefaultSpace(app)?.toLongOrNull()
        val permission = TokenStore.getDefaultPermission(app)

        val resolver = app.contentResolver
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

        // API 29+ 用 RELATIVE_PATH 表示文件夹；更低版本退回 DATA 的父目录
        val hasRelativePath = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q
        val projection = if (hasRelativePath) {
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.RELATIVE_PATH
            )
        } else {
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATA
            )
        }

        val selection = "${MediaStore.Images.Media.DATE_ADDED} > ?"
        val selectionArgs = arrayOf(lastSync.toString())

        var uploaded = 0
        var failed = 0
        var maxDateAdded = lastSync

        try {
            resolver.query(collection, projection, selection, selectionArgs, "${MediaStore.Images.Media.DATE_ADDED} ASC")
                ?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                    val pathCol = cursor.getColumnIndex(
                        if (hasRelativePath) MediaStore.Images.Media.RELATIVE_PATH
                        else MediaStore.Images.Media.DATA
                    )

                    val tmpDir = File(app.cacheDir, "sync").apply { mkdirs() }
                    val repo = ImgBagsRepository(app)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: "image_$id.jpg"
                        val dateAdded = cursor.getLong(dateCol)
                        val rawPath = if (pathCol >= 0) cursor.getString(pathCol) else null
                        val folder = rawPath?.trimEnd('/')?.substringAfterLast('/')?.ifEmpty { null }

                        maxDateAdded = maxOf(maxDateAdded, dateAdded)

                        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                            .buildUpon()
                            .appendId(id)
                            .build()

                        val ext = name.substringAfterLast('.', "jpg")
                        val tmp = File(tmpDir, "sync_${id}.$ext")
                        try {
                            resolver.openInputStream(uri)?.use { input ->
                                tmp.outputStream().use { output -> input.copyTo(output) }
                            } ?: throw IllegalStateException("无法读取图片流")

                            repo.uploadFile(
                                tmp,
                                targetSpace,
                                permission,
                                folder?.let { "手机相册/$it" }
                            )
                            uploaded++
                        } catch (e: Exception) {
                            failed++
                        } finally {
                            if (tmp.exists()) tmp.delete()
                        }
                    }
                }
        } catch (e: Exception) {
            return if (failed == 0) Result.retry() else Result.success()
        }

        // 记录本次同步到的时间点，避免下轮重复
        if (maxDateAdded > lastSync) {
            TokenStore.setLastSync(app, maxDateAdded)
        }

        return Result.success()
    }
}
