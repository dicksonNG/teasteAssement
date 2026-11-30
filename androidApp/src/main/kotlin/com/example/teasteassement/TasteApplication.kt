package com.example.teasteassement

import android.app.Application
import com.example.teasteassement.di.initKoinAndroid

class TasteApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoinAndroid(this, isDebug = BuildConfig.DEBUG)
    }
}
