package com.example.teasteassement.di

import org.koin.mp.KoinPlatform
import com.example.teasteassement.core.deeplink.DeepLinkHandler
import com.example.teasteassement.core.config.AppConfig
import com.example.teasteassement.core.config.FeatureFlags
import kotlin.experimental.ExperimentalNativeApi

/** Swift entry point: call `KoinIosKt.startKoinIos()` once at app launch. */
@OptIn(ExperimentalNativeApi::class)
fun startKoinIos() {
    initKoin(AppConfig(
        useMockAiFallback = Platform.isDebugBinary,
        features = FeatureFlags(), // AI phone booking is hidden for now.
    ))
}

/** Swift entry point for `.onOpenURL`: `KoinIosKt.handleDeepLink(url: url.absoluteString)`. */
fun handleDeepLink(url: String): Boolean = KoinPlatform.getKoin().get<DeepLinkHandler>().handle(url)
