package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.core.location.GeoPoint
import com.example.teasteassement.feature.booking.domain.model.DeparturePlan
import com.example.teasteassement.feature.booking.domain.model.DepartureOrigin
import com.example.teasteassement.feature.booking.domain.model.PlannedVisit
import com.example.teasteassement.feature.chat.domain.repository.LocationProvider
import com.example.teasteassement.feature.profile.domain.repository.TasteProfileRepository
import com.example.teasteassement.feature.transit.domain.TransitTextFormatter
import com.example.teasteassement.feature.transit.domain.repository.MetroAreaDirectory
import com.example.teasteassement.feature.transit.domain.repository.TransitPlanner
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** Works out when to leave home (or the current spot) to reach a planned visit on time by SkyTrain. */
class PlanDepartureUseCase(
    private val planner: TransitPlanner,
    private val locationProvider: LocationProvider,
    private val tasteProfiles: TasteProfileRepository,
    private val areas: MetroAreaDirectory,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    /** null when origin/destination unknown, visit in the past or >14 days ahead, or no transit option. Never throws. */
    suspend operator fun invoke(visit: PlannedVisit, origin: DepartureOrigin): DeparturePlan? =
        suspendRunCatching { plan(visit, origin) }.getOrNull()

    private suspend fun plan(visit: PlannedVisit, origin: DepartureOrigin): DeparturePlan? {
        val destination = visit.destination ?: return null
        val now = clock.now()
        val start = Instant.fromEpochMilliseconds(visit.startEpochMillis)
        if (start <= now || start > now + 14.days) return null

        val from: GeoPoint
        val label: String
        when (origin) {
            DepartureOrigin.HOME_AREA -> {
                val id = tasteProfiles.observeTasteProfile().first().homeAreaId ?: return null
                val area = areas.byId(id) ?: return null
                from = area.centroid
                label = area.name
            }
            DepartureOrigin.CURRENT_LOCATION -> {
                from = locationProvider.getCurrentLocation() ?: return null
                label = "目前位置"
            }
        }

        val estimate = planner.estimate(from, destination, start) ?: return null
        val rawLeave = visit.startEpochMillis - (estimate.totalMinutes + BUFFER_MINUTES) * MILLIS_PER_MINUTE
        val leaveMillis = rawLeave - rawLeave.mod(ROUND_MILLIS)
        return DeparturePlan(
            leaveAtEpochMillis = leaveMillis,
            text = TransitTextFormatter.departureText(Instant.fromEpochMilliseconds(leaveMillis), estimate, timeZone),
            estimate = estimate,
            origin = origin,
            originLabel = label,
        )
    }


    private companion object {
        const val BUFFER_MINUTES = 10L
        const val MILLIS_PER_MINUTE = 60_000L
        const val ROUND_MILLIS = 5 * MILLIS_PER_MINUTE
    }
}
