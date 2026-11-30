package com.imgbags.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.imgbags.app.data.ImgBagsRepository
import java.io.File

/**
 * 上传单张图片的后台任务。
 * 拍照后立即调用，即使 App 退到后台也能完成上传。
 */
class UploadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val filePath = inputData.getString("file_path") ?: return Result.failure()
        val spaceId = inputData.getLong("space_id", 0L).let { if (it == 0L) null else it }

        val file = File(filePath)
        if (!file.exists()) {
            return Result.failure()
        }

        return try {
            val repo = ImgBagsRepository(applicationContext)
            repo.uploadFile(file, spaceId, permission = 1, note = null)
            file.delete() // 上传成功后清理临时文件
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
