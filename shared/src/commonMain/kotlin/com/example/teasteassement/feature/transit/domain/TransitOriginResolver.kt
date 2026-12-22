package com.example.teasteassement.feature.transit.domain

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.core.location.MetroVancouverBounds
import com.example.teasteassement.feature.chat.domain.repository.LocationProvider
import com.example.teasteassement.feature.profile.domain.repository.TasteProfileRepository
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import com.example.teasteassement.feature.transit.domain.model.OriginKind
import com.example.teasteassement.feature.transit.domain.model.ResolvedOrigin
import com.example.teasteassement.feature.transit.domain.repository.MetroAreaDirectory
import kotlinx.coroutines.flow.first

/** Decides where a trip starts. One place so cards, detail and the visit sheet agree. */
class TransitOriginResolver(
    private val locationProvider: LocationProvider,
    private val tasteProfiles: TasteProfileRepository,
    private val areas: MetroAreaDirectory,
) {
    /** GPS counts only inside [MetroVancouverBounds]. AUTO = GPS, else home area. Never throws. */
    suspend fun resolve(choice: OriginChoice): ResolvedOrigin? = when (choice) {
        OriginChoice.CURRENT_LOCATION -> gps()
        OriginChoice.HOME_AREA -> home()
        OriginChoice.AUTO -> gps() ?: home()
    }

    /** In-bounds GPS or null: the ONLY location allowed into the Gemini prompt (never the home area). */
    suspend fun promptLocation(): GeoPoint? = gps()?.point

    private suspend fun gps(): ResolvedOrigin? =
        suspendRunCatching { locationProvider.getCurrentLocation() }.getOrNull()
            ?.takeIf(MetroVancouverBounds::contains)
            ?.let { ResolvedOrigin(it, OriginKind.CURRENT_LOCATION, CURRENT_LOCATION_LABEL) }

    private suspend fun home(): ResolvedOrigin? = suspendRunCatching {
        val id = tasteProfiles.observeTasteProfile().first().homeAreaId ?: return@suspendRunCatching null
        val area = areas.byId(id) ?: return@suspendRunCatching null
        ResolvedOrigin(area.centroid, OriginKind.HOME_AREA, area.name)
    }.getOrNull()

    companion object {
        const val CURRENT_LOCATION_LABEL = "目前位置"
    }
}
