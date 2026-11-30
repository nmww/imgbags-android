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
 *
 * 同步结果（成功/失败数量、时间）写回 DataStore，供设置页展示，
 * 解决"点了立即同步没反应、看不到任何反馈"的问题。
 */
class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val MAX_PER_RUN = 200 // 单次最多上传张数，避免首次全量扫描超时
    }

    override suspend fun doWork(): Result {
        val app = applicationContext

        val token = TokenStore.getToken(app)
        if (token.isNullOrBlank()) {
            TokenStore.setLastSyncResult(app, "同步跳过：尚未登录")
            return Result.success()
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
        var scanned = 0
        var maxDateAdded = lastSync

        try {
            resolver.query(
                collection, projection, selection, selectionArgs,
                "${MediaStore.Images.Media.DATE_ADDED} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val pathCol = cursor.getColumnIndex(
                    if (hasRelativePath) MediaStore.Images.Media.RELATIVE_PATH
                    else MediaStore.Images.Media.DATA
                )

                val tmpDir = File(app.cacheDir, "sync").apply { mkdirs() }
                val repo = ImgBagsRepository(app)

                while (cursor.moveToNext() && uploaded < MAX_PER_RUN) {
                    scanned++
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "image_$id.jpg"
                    val dateAdded = cursor.getLong(dateCol)
                    val rawPath = if (pathCol >= 0) cursor.getString(pathCol) else null
                    val folder = rawPath?.trimEnd('/')?.substringAfterLast('/')?.ifEmpty { null }

                    val uri = android.content.ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id
                    )

                    val ext = name.substringAfterLast('.', "jpg").take(8)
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
                        maxDateAdded = maxOf(maxDateAdded, dateAdded)
                    } catch (e: Exception) {
                        failed++
                    } finally {
                        if (tmp.exists()) tmp.delete()
                    }
                }
            }
        } catch (e: Exception) {
            TokenStore.setLastSyncResult(app, "同步失败：${e.message ?: "无法读取相册"}")
            return Result.retry()
        }

        // 记录本次同步到的时间点，避免下轮重复
        if (maxDateAdded > lastSync) {
            TokenStore.setLastSync(app, maxDateAdded)
        }

        val summary = if (scanned == 0) {
            "同步完成：没有新照片"
        } else {
            "同步完成：成功 $uploaded 张，失败 $failed 张" +
                if (uploaded >= MAX_PER_RUN) "（已达单次上限，下次继续）" else ""
        }
        TokenStore.setLastSyncResult(app, summary)
        return Result.success()
    }
}
