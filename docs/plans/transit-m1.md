# Transit-aware dining — Milestone 1 spec

Approved plan (kmp-architect, 2026-12-22). Every agent working on M1 follows this file and `CLAUDE.md`.
Branch: `feature/transit-m1`. No backend in M1. No new Gemini calls. No Room migration.

## Scope (M1 + home-area option)
1. Offline SkyTrain estimate on restaurant cards and the detail screen: 「SkyTrain 約 25 分鐘，唔使轉車」, 「近 Metrotown 站 · 行 6 分鐘」. Falls back to the existing distance pill when no station is within walking range.
2. Chat understands transit constraints 「近 SkyTrain」「近站」「唔好轉車」「唔使轉車」「30 分鐘內」: parsed on device (zero tokens), cards re-ordered (never dropped), one short Cantonese line added to the Gemini prompt.
3. New 「加入日曆／計出門時間」 bottom sheet on the restaurant detail screen: date, time, party size, origin 「屋企」/「目前位置」; live preview 「6:25 出門搭 Expo Line（約 35 分鐘）」; adds a calendar event only (no BookingRecord, no DB change).
4. Home area picker in Profile (coarse area id only, stored on device, never shared in M1).
5. AI phone booking (Vapi) and the chat top-bar 「我嘅訂位」 icon hidden behind `FeatureFlags(voiceBooking = false)`.
6. Detail screen: 「出發前請 check TransLink」 hint, 「TransLink 服務通告」 button (opens alerts page), attribution text.
7. GTFS extraction tool producing a committed Kotlin data file.
8. Places cost fix (client part): cards no longer call Places; Places runs once when the detail screen opens and its result is saved into the card JSON.

## Decisions already made (do not re-open)
- Labels 「約」/「SkyTrain 估算」. Card 「營業中」 badge only appears after the detail screen has loaded Places data.
- Departure origin: home area if chosen and set, else current location.
- Android calendar: departure line only (first line of description), no extra reminder. iOS: one `EKAlarm` per `alarmMinutesBefore` entry.
- Attribution text exactly: `Contains information licensed under the Open Government Licence - TransLink.`
- Raw feed lives in `tools/gtfs/input/google_transit.zip` (git-ignored, do not commit). SkyTrain routes in this feed: `route_type = 1`; Expo Line `30053`, Millennium Line `30052`, Canada Line `13686`.

## Domain contracts (pure Kotlin)
```kotlin
// core/location/GeoPoint.kt — moved here from feature/chat/domain/model/ChatMessage.kt.
// Keep `typealias GeoPoint = com.example.teasteassement.core.location.GeoPoint` in ChatMessage.kt so existing imports compile.

// core/config/FeatureFlags.kt
data class FeatureFlags(val voiceBooking: Boolean = false)
// AppConfig += val features: FeatureFlags = FeatureFlags()

// feature/transit/domain/model/Transit.kt
enum class TransitLine(val displayName: String) { EXPO("Expo Line"), MILLENNIUM("Millennium Line"), CANADA("Canada Line") }
data class TransitStation(val id: String, val name: String, val lines: Set<TransitLine>, val point: GeoPoint)
enum class EstimateSource { OFFLINE_SKYTRAIN, LIVE_ROUTING }
data class TransitEstimate(
    val totalMinutes: Int, val walkToStationMinutes: Int, val rideMinutes: Int, val walkFromStationMinutes: Int,
    val transfers: Int, val boardStation: TransitStation?, val alightStation: TransitStation?,
    val lines: List<TransitLine>,   // riding order
    val summary: String?,           // LIVE only
    val source: EstimateSource,
)
data class StationProximity(val station: TransitStation, val walkMinutes: Int)
data class TransitConstraints(val nearSkyTrain: Boolean = false, val noTransfer: Boolean = false, val maxMinutes: Int? = null) {
    val isEmpty: Boolean get() = !nearSkyTrain && !noTransfer && maxMinutes == null
}
// feature/transit/domain/model/MetroArea.kt
data class MetroArea(val id: String, val name: String, val centroid: GeoPoint)
// feature/transit/domain/model/TransitLinks.kt
object TransitLinks {
    const val ALERTS_URL: String = /* TransLink service alerts page; user verifies exact URL */ ""
    const val ATTRIBUTION: String = "Contains information licensed under the Open Government Licence - TransLink."
}

// feature/transit/domain/repository/TransitPlanner.kt
interface TransitPlanner {
    /** Never throws. null = no sensible transit option (caller shows the distance pill). */
    suspend fun estimate(origin: GeoPoint, destination: GeoPoint, arriveBy: Instant? = null): TransitEstimate?
    /** Nearest SkyTrain station within walking range, or null. Offline, never throws. */
    fun nearestStation(point: GeoPoint): StationProximity?
}
// feature/transit/domain/repository/MetroAreaDirectory.kt
interface MetroAreaDirectory { val all: List<MetroArea>; fun byId(id: String): MetroArea?; fun nearest(point: GeoPoint): MetroArea }

// feature/transit/domain/ (pure objects)
object TransitTextFormatter {
    fun cardText(estimate: TransitEstimate): String          // "SkyTrain 約 25 分鐘，唔使轉車" / "SkyTrain 約 32 分鐘，轉 1 次車"
    fun stationText(proximity: StationProximity): String     // "近 Metrotown 站 · 行 6 分鐘"
    fun departureText(leaveAt: Instant, estimate: TransitEstimate, timeZone: TimeZone): String // "6:25 出門搭 Expo Line（約 35 分鐘）"
}
object TransitConstraintParser { fun parse(text: String): TransitConstraints }
object TransitConstraintRanker {
    fun meets(hint: TransitHint?, constraints: TransitConstraints): Boolean?   // null = unknown
    /** Stable: satisfied first, then unknown, then not satisfied. Never drops items. */
    fun <T> rank(items: List<T>, hintOf: (T) -> TransitHint?, constraints: TransitConstraints): List<T>
}

// feature/chat/domain/model/ChatMessage.kt
data class TransitHint(val text: String, val stationText: String?, val totalMinutes: Int, val transfers: Int,
                       val lines: List<TransitLine>, val source: EstimateSource)
// RestaurantCardInfo += val transit: TransitHint? = null, val meetsTransitConstraints: Boolean? = null,
//                       val isPlaceDetailLoaded: Boolean = false   (true once the detail screen fetched Places)
// ChatRepository.sendMessage(..., transitConstraints: TransitConstraints = TransitConstraints())
// ChatRepository.enrichRestaurantDetail(messageId: Long, index: Int): Result<Unit>  — Places once, saved into card JSON
// feature/chat/domain/usecase/EnrichRestaurantDetailUseCase(messageId, index)

// feature/booking/domain/model/PlannedVisit.kt
data class PlannedVisit(val restaurantName: String, val address: String?, val destination: GeoPoint?, val partySize: Int, val startEpochMillis: Long)
enum class DepartureOrigin { HOME_AREA, CURRENT_LOCATION }
data class DeparturePlan(val leaveAtEpochMillis: Long, val text: String, val estimate: TransitEstimate,
                         val origin: DepartureOrigin, val originLabel: String)

// CHANGED: platform only adds a ready-made event; domain builds it.
interface BookingCalendar { suspend fun addEvent(details: CalendarEventDetails): Result<Unit> }
// CalendarEventDetails += val alarmMinutesBefore: List<Int> = listOf(ALARM_MINUTES_BEFORE)
//   from(record, now, timeZone) unchanged (Vapi path); new forVisit(visit, departure: DeparturePlan?, timeZone)
// AddBookingToCalendarUseCase -> calendar.addEvent(CalendarEventDetails.from(record, clock.now(), tz))

class PlanDepartureUseCase(planner: TransitPlanner, locationProvider: LocationProvider, tasteProfiles: TasteProfileRepository,
                           areas: MetroAreaDirectory, clock: Clock, timeZone: TimeZone) {
    /** null when origin/destination unknown, visit in the past or >14 days ahead, or no transit option. Never throws. */
    suspend operator fun invoke(visit: PlannedVisit, origin: DepartureOrigin): DeparturePlan?
}
class AddVisitToCalendarUseCase(calendar: BookingCalendar, timeZone: TimeZone) {
    suspend operator fun invoke(visit: PlannedVisit, departure: DeparturePlan?): Result<Unit>   // CalendarError on failure
}

// feature/profile/domain/model/TasteProfile.kt += val homeAreaId: String? = null   (DataStore key "home_area_id")
```

## Rules
- Walking: 5 km/h × 1.3 detour factor; boarding/alighting candidates = 3 nearest stations within 1.2 km.
- Offline routing: Dijkstra over (station, line) with a 5-minute transfer penalty; fewest transfers on ties; return null when walking the whole way is faster than the ride option.
- Leave time = start − totalMinutes − 10-minute buffer, rounded down to 5 minutes. Calendar alarms = [(start − leave) + 5 min, 30 min], deduplicated. No plan → today's single 30-minute alarm.
- Visits in the past or more than 14 days ahead → no departure plan (event still added).
- Home area: store only the id; 「用目前位置揀最近」 snaps to the nearest area and discards coordinates.
- `CompositeTransitPlanner`: in M1 delegates to the offline planner; LRU 64 entries, 15-min TTL, origin rounded to 3 dp, destination to 4 dp, 15-min time bucket, per-key single-flight, session budget 30 live calls (live provider is null in M1). Injected `Clock`.
- Feature flag off → `VapiConfig` built with blank keys in `BookingModule` (so `isAvailable == false`) and `ChatUiState.showBookingHistory == false`.
- Cantonese copy, no emojis, icons from `core/designsystem/AppIcons` (add `Train`, `DirectionsTransit`, `CalendarAddOn`).

## Work split (order)
1. **D1 contracts** (domain-data-engineer) — blocks the rest.
2. In parallel after D1:
   - **D2/G1/D3/D4** (domain-data-engineer): `tools/gtfs/extract_skytrain.main.kts` + `tools/gtfs/README.md` → generated `feature/transit/data/skytrain/SkyTrainNetworkData.kt` (header with feed date), `OfflineSkyTrainPlanner`, `StaticMetroAreaDirectory` (stations + ~15 neighbourhoods), `CompositeTransitPlanner`, `feature/transit/di/TransitModule.kt`.
   - **D6** (domain-data-engineer, same agent as D2): `PlanDepartureUseCase`, `AddVisitToCalendarUseCase`, `AddBookingToCalendarUseCase` → `addEvent`, `BookingModule` flag gate, `home_area_id` DataStore key.
   - **P1/P2** (platform-engineer): `CalendarLauncher` expect/android/ios `addEvent(details)`; pass `FeatureFlags()` in `KoinAndroid.kt`/`KoinIos.kt`.
   - **U1–U6** (compose-ui-engineer): icons, transit pill on cards, detail transit section + hint + alerts button + attribution, `feature/booking/presentation/visit/` sheet, hide 「我嘅訂位」, Profile home-area picker + 「關於資料來源」.
3. **D5** (domain-data-engineer): enricher (no Places on cards, offline transit hint), `enrichRestaurantDetail`, constraints parser/ranker/prompt line, card JSON fields with defaults, fakes.
4. **Tests** (test-engineer), then both builds and both test runs.
