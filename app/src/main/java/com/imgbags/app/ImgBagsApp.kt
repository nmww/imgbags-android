package com.imgbags.app

import android.app.Application

class ImgBagsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: ImgBagsApp
            private set
    }
}
