package com.example.teasteassement.di

import com.example.teasteassement.core.common.AppLog
import com.example.teasteassement.core.config.AppConfig
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

/** Common Koin entry point; platforms add their own configuration via [appDeclaration]. */
fun initKoin(appConfig: AppConfig, appDeclaration: KoinAppDeclaration = {}): KoinApplication = startKoin {
    AppLog.enabled = appConfig.debugLogging
    appDeclaration()
    modules(module { single { appConfig } }, appModule, platformModule)
}
