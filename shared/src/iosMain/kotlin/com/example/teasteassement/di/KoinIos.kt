package com.example.teasteassement.di

import com.example.teasteassement.core.config.AppConfig
import kotlin.experimental.ExperimentalNativeApi

/** Swift entry point: call `KoinIosKt.startKoinIos()` once at app launch. */
@OptIn(ExperimentalNativeApi::class)
fun startKoinIos() {
    initKoin(AppConfig(useMockAiFallback = Platform.isDebugBinary))
}
