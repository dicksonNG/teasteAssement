package com.example.teasteassement.di

import android.content.Context
import com.example.teasteassement.core.config.AppConfig
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.logger.Level

/** Call once from `Application.onCreate()`; pass `BuildConfig.DEBUG` as [isDebug]. */
fun initKoinAndroid(context: Context, isDebug: Boolean) {
    initKoin(AppConfig(useMockAiFallback = isDebug)) {
        androidLogger(Level.ERROR)
        androidContext(context.applicationContext)
    }
}
