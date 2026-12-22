package com.example.teasteassement.di

import org.koin.mp.KoinPlatform
import com.example.teasteassement.core.deeplink.DeepLinkHandler
import android.content.Intent
import android.content.Context
import com.example.teasteassement.core.config.AppConfig
import com.example.teasteassement.core.config.FeatureFlags
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.logger.Level

/** Call once from `Application.onCreate()`; pass `BuildConfig.DEBUG` as [isDebug]. */
fun initKoinAndroid(context: Context, isDebug: Boolean) {
    initKoin(AppConfig(
        useMockAiFallback = isDebug,
        features = FeatureFlags(), // AI phone booking is hidden for now.
    )) {
        androidLogger(Level.ERROR)
        androidContext(context.applicationContext)
    }
}

/** Call from `MainActivity.onCreate` / `onNewIntent`: routes `vancitydine://` links into the app. */
fun handleDeepLinkIntent(intent: Intent?): Boolean {
    val url = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString ?: return false
    return KoinPlatform.getKoin().get<DeepLinkHandler>().handle(url)
}
