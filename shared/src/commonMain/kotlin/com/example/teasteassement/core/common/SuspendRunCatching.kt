package com.example.teasteassement.core.common

import kotlin.coroutines.cancellation.CancellationException

/** Like [runCatching] but never swallows coroutine cancellation. */
suspend inline fun <T> suspendRunCatching(crossinline block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
