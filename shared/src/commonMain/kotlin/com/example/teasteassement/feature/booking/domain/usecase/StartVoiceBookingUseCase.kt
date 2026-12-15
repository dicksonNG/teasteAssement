package com.example.teasteassement.feature.booking.domain.usecase

import com.example.teasteassement.core.common.suspendRunCatching
import com.example.teasteassement.feature.booking.domain.model.BookingRequest
import com.example.teasteassement.feature.booking.domain.model.PhoneNumbers
import com.example.teasteassement.feature.booking.domain.model.VoiceBookingError
import com.example.teasteassement.feature.booking.domain.repository.VoiceBookingRepository

/**
 * Validates and normalises the form, then asks the repository to place the call.
 * Nothing is dialled unless every rule passes.
 */
class StartVoiceBookingUseCase(
    private val repository: VoiceBookingRepository,
) {
    /** False when Vapi keys are missing: the UI hides the feature. */
    val isAvailable: Boolean get() = repository.isLiveCallingConfigured

    suspend operator fun invoke(request: BookingRequest): Result<String> {
        val validated = validate(request).getOrElse { return Result.failure(it) }
        return suspendRunCatching { repository.startCall(validated) }
    }

    /** Pure check, also used by the UI before asking the user to confirm a real call. */
    fun validate(request: BookingRequest): Result<BookingRequest> {
        fun invalid(message: String) = Result.failure<BookingRequest>(VoiceBookingError.InvalidInput(message))

        if (request.restaurantName.isBlank()) return invalid("搵唔到餐廳名，請返去再試。")
        if (request.partySize !in MIN_PARTY..MAX_PARTY) return invalid("人數要喺 $MIN_PARTY 至 $MAX_PARTY 位之間。")
        if (request.dateTimeText.isBlank()) return invalid("請揀或者輸入想訂嘅日子同時間。")
        if (request.customerName.isBlank()) return invalid("請輸入用嚟登記嘅名。")

        val callback = PhoneNumbers.toE164NorthAmerica(request.customerCallbackPhone)
            ?: return invalid("請輸入有效嘅聯絡電話（例如 604-555-0123）。")

        if (request.targetPhoneNumber.isBlank()) return invalid("請輸入餐廳電話，AI 先可以打過去。")
        val target = PhoneNumbers.toE164NorthAmerica(request.targetPhoneNumber)
            ?: return invalid("餐廳電話格式唔啱，請輸入 10 位數字。")

        return Result.success(
            request.copy(
                restaurantName = request.restaurantName.trim(),
                targetPhoneNumber = target,
                dateTimeText = request.dateTimeText.trim(),
                customerName = request.customerName.trim(),
                customerCallbackPhone = callback,
                specialNotes = request.specialNotes?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }

    private companion object {
        const val MIN_PARTY = 1
        const val MAX_PARTY = 10
    }
}
