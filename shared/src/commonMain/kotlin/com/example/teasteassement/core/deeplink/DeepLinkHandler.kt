package com.example.teasteassement.core.deeplink

import com.example.teasteassement.feature.profile.domain.share.TasteProfileShareCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-level inbox for incoming `vancitydine://` links (Android intent filter / iOS `onOpenURL`).
 *
 * A link is held until a screen [consume]s it, so it isn't lost on a cold start when the link
 * arrives before any screen is listening. The navigation graph reacts by opening the profile
 * screen, whose ViewModel shows the import confirmation dialog.
 */
class DeepLinkHandler {
    private val _pendingProfileLink = MutableStateFlow<String?>(null)
    val pendingProfileLink: StateFlow<String?> = _pendingProfileLink.asStateFlow()

    /** @return `true` if [url] is a taste-card link this app handles. */
    fun handle(url: String): Boolean {
        if (!url.startsWith(TasteProfileShareCodec.LINK_PREFIX, ignoreCase = true)) return false
        _pendingProfileLink.value = url
        return true
    }

    fun consume() {
        _pendingProfileLink.value = null
    }
}
