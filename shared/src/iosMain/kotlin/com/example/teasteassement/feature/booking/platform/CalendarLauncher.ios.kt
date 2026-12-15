package com.example.teasteassement.feature.booking.platform

import com.example.teasteassement.feature.booking.domain.model.BookingRecord
import com.example.teasteassement.feature.booking.domain.model.CalendarError
import com.example.teasteassement.feature.booking.domain.model.CalendarEventDetails
import com.example.teasteassement.feature.booking.domain.repository.BookingCalendar
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import platform.EventKit.EKAlarm
import platform.EventKit.EKEntityType
import platform.EventKit.EKEvent
import platform.EventKit.EKEventStore
import platform.EventKit.EKSpan
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSSelectorFromString
import platform.Foundation.dateWithTimeIntervalSince1970
import kotlin.coroutines.resume
import kotlin.time.Clock

actual class CalendarLauncher : BookingCalendar {

    private val store = EKEventStore()

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    actual override suspend fun addRestaurantBookingToCalendar(record: BookingRecord): Result<Unit> =
        withContext(Dispatchers.Main) {
            if (!requestAccess()) {
                return@withContext Result.failure(
                    CalendarError("未有日曆權限，請去「設定 > 食乜好 > 日曆」開啟再試。"),
                )
            }
            val calendar = store.defaultCalendarForNewEvents
                ?: return@withContext Result.failure(CalendarError("搵唔到預設日曆，請喺「日曆」App 設定一個。"))

            val details = CalendarEventDetails.from(record, Clock.System.now(), TimeZone.currentSystemDefault())
            val event = EKEvent.eventWithEventStore(store).apply {
                title = details.title
                location = details.location
                notes = details.description
                startDate = NSDate.dateWithTimeIntervalSince1970(details.startEpochMillis / 1000.0)
                endDate = NSDate.dateWithTimeIntervalSince1970(details.endEpochMillis / 1000.0)
                setCalendar(calendar)
                addAlarm(EKAlarm.alarmWithRelativeOffset(-CalendarEventDetails.ALARM_MINUTES_BEFORE * 60.0))
            }

            memScoped {
                val error = alloc<ObjCObjectVar<NSError?>>()
                if (store.saveEvent(event, EKSpan.EKSpanThisEvent, true, error.ptr)) {
                    Result.success(Unit)
                } else {
                    Result.failure(CalendarError("加入日曆失敗：${error.value?.localizedDescription ?: "未知錯誤"}"))
                }
            }
        }

    /** iOS 17+: write-only access (enough to add events). Older iOS: full event access. */
    @OptIn(ExperimentalForeignApi::class)
    private suspend fun requestAccess(): Boolean = suspendCancellableCoroutine { cont ->
        val completion: (Boolean, NSError?) -> Unit = { granted, _ -> if (cont.isActive) cont.resume(granted) }
        if (store.respondsToSelector(NSSelectorFromString("requestWriteOnlyAccessToEventsWithCompletion:"))) {
            store.requestWriteOnlyAccessToEventsWithCompletion(completion)
        } else {
            @Suppress("DEPRECATION")
            store.requestAccessToEntityType(EKEntityType.EKEntityTypeEvent, completion)
        }
    }
}
