package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.booking.domain.model.DeparturePlan
import com.example.teasteassement.feature.booking.domain.model.PlannedVisit
import com.example.teasteassement.feature.transit.domain.TransitOriginResolver
import com.example.teasteassement.feature.transit.domain.TransitTextFormatter
import com.example.teasteassement.feature.transit.domain.model.OriginChoice
import com.example.teasteassement.feature.transit.domain.model.TransitOption
import com.example.teasteassement.feature.transit.domain.repository.TransitPlanner
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** Works out when to leave home (or the current spot) to reach a planned visit on time. */
class PlanDepartureUseCase(
    private val resolver: TransitOriginResolver,
    private val planner: TransitPlanner,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    /** null when origin/destination unknown, visit in the past or >14 days ahead, or an Unavailable option. Never throws. */
    suspend operator fun invoke(visit: PlannedVisit, choice: OriginChoice): DeparturePlan? =
        suspendRunCatching { plan(visit, choice) }.getOrNull()

    private suspend fun plan(visit: PlannedVisit, choice: OriginChoice): DeparturePlan? {
        val destination = visit.destination ?: return null
        val now = clock.now()
        val start = Instant.fromEpochMilliseconds(visit.startEpochMillis)
        if (start <= now || start > now + 14.days) return null

        val origin = resolver.resolve(choice) ?: return null
        val option = planner.plan(origin.point, destination, start)
        val travelMinutes = when (option) {
            is TransitOption.Ride -> option.estimate.totalMinutes + RIDE_BUFFER_MINUTES
            is TransitOption.WalkOnly -> option.walkMinutes + WALK_BUFFER_MINUTES
            is TransitOption.Unavailable -> return null
        }
        val rawLeave = visit.startEpochMillis - travelMinutes * MILLIS_PER_MINUTE
        val leaveMillis = rawLeave - rawLeave.mod(ROUND_MILLIS)
        return DeparturePlan(
            leaveAtEpochMillis = leaveMillis,
            text = TransitTextFormatter.departureText(Instant.fromEpochMilliseconds(leaveMillis), option, timeZone),
            option = option,
            origin = origin.kind,
            originLabel = origin.label,
        )
    }

    private companion object {
        const val RIDE_BUFFER_MINUTES = 10L
        const val WALK_BUFFER_MINUTES = 5L
        const val MILLIS_PER_MINUTE = 60_000L
        const val ROUND_MILLIS = 5 * MILLIS_PER_MINUTE
    }
}
