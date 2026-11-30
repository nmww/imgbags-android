package com.imgbags.app.sync

import android.content.Context
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Data

/** 上传调度器：供拍照/选图后调用，把上传交给后台任务执行 */
object UploadScheduler {

    fun enqueue(context: Context, filePath: String, spaceId: Long?) {
        val data = Data.Builder()
            .putString("file_path", filePath)
            .putLong("space_id", spaceId ?: 0L)
            .build()
        val request = OneTimeWorkRequestBuilder<UploadWorker>()
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }
}
