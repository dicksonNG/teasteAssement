package com.example.teasteassement.feature.booking

import com.example.teasteassement.BuildKonfig
import com.example.teasteassement.core.config.AppConfig
import com.example.teasteassement.core.config.FeatureFlags
import com.example.teasteassement.feature.booking.data.remote.VapiConfig
import com.example.teasteassement.feature.booking.di.bookingModule
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * Teaching note: the feature flag is enforced where the Vapi config is built (bookingModule). We load the real
 * module into a throw-away Koin container with only an AppConfig, then ask it for the VapiConfig. Nothing else
 * (database, HTTP) is resolved, because Koin singletons are lazy.
 */
class VoiceBookingFeatureFlagTest {

    private fun vapiConfig(flags: FeatureFlags): VapiConfig {
        val config = module { single { AppConfig(useMockAiFallback = false, features = flags) } }
        val modules: List<Module> = listOf(config, bookingModule)
        return koinApplication { modules(modules) }.koin.get()
    }

    @Test
    fun flagOffBlanksTheVapiKeysEvenWhenTheBuildHasThem() {
        val vapi = vapiConfig(FeatureFlags(voiceBooking = false))

        assertEquals("", vapi.apiKey)
        assertEquals("", vapi.phoneNumberId)
        assertFalse(vapi.isConfigured, "voice booking must report itself unavailable")
    }

    @Test
    fun flagOnUsesTheBuildKeys() {
        val vapi = vapiConfig(FeatureFlags(voiceBooking = true))

        assertEquals(BuildKonfig.VAPI_API_KEY, vapi.apiKey)
        assertEquals(BuildKonfig.VAPI_PHONE_NUMBER_ID, vapi.phoneNumberId)
    }
}
