package com.imgbags.app.network

import com.imgbags.app.data.TokenStore
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    /** 后端站点地址，可在登录页修改（存 DataStore）。默认指向已部署实例。 */
    const val DEFAULT_BASE_URL = "https://sanxiabanban-imgbags.ms.show/app-api.php/"

    private var retrofit: Retrofit? = null
    private var currentBaseUrl: String = DEFAULT_BASE_URL

    fun setBaseUrl(url: String) {
        currentBaseUrl = if (url.endsWith("/")) url else "$url/"
        retrofit = null
    }

    private fun client(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    fun api(): ImgBagsApi {
        retrofit?.let { return it.create(ImgBagsApi::class.java) }
        val r = Retrofit.Builder()
            .baseUrl(currentBaseUrl)
            .client(client())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        retrofit = r
        return r.create(ImgBagsApi::class.java)
    }
}
