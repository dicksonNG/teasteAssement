package com.example.teasteassement.fakes

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandler
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope

/**
 * 📘 GOTCHA — MockEngine + runTest + timeouts
 *
 * By default MockEngine answers on a REAL background thread. While the test waits
 * for it, runTest sees nothing to do and fast-forwards VIRTUAL time — so any
 * timeout in the code (HttpTimeout, withTimeoutOrNull…) "expires" instantly and
 * the test fails with HttpRequestTimeoutException before the fake server replies.
 *
 * Fix: run the fake server on the test's own scheduler, so everything shares one
 * virtual clock and responses arrive at "time 0".
 */
fun TestScope.testMockEngine(handler: MockRequestHandler): MockEngine =
    MockEngine(
        MockEngineConfig().apply {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler(handler)
        },
    )
