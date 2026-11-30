package com.example.teasteassement.core.di

/** Koin qualifiers for injected [kotlinx.coroutines.CoroutineDispatcher]s. */
enum class AppDispatcher {
    IO,
    DEFAULT,
}
