package com.example.teasteassement.feature.chat.presentation

import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.OpeningHoursFormatter
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.model.bookingOption
import kotlin.math.roundToInt
import kotlin.time.Clock

internal fun ChatMessage.toUi(nowMillis: Long = Clock.System.now().toEpochMilliseconds()): ChatMessageUi = ChatMessageUi(
    id = id,
    isFromUser = author == MessageAuthor.USER,
    text = text,
    restaurants = restaurants.mapIndexed { index, r ->
        RestaurantCardUi(
            key = "$id-$index",
            messageId = id,
            index = index,
            name = r.name,
            cuisine = r.cuisine,
            district = r.district,
            address = r.address,
            isAddressVerified = r.isAddressVerified,
            priceRange = r.priceRange,
            ratingLabel = r.ratingLabel(),
            signatureDishes = r.signatureDishes,
            reviewSummary = r.reviewSummary,
            reason = r.reason,
            thumbnailUrl = r.photoUrls.firstOrNull(),
            mapsLocation = r.mapsLocation,
            bookingUrl = r.bookingOption().url,
            openStatus = r.openStatusUi(nowMillis),
            distanceText = r.distanceText,
            transit = r.transit?.let { TransitPillUi(it.text, it.stationText?.takeIf { s -> s != it.text }) },
            transitConstraintNote = r.transitConstraintNote(),
        )
    },
)

/**
 * Open/closed badge, shown on cards and the detail screen only once the detail screen has loaded
 * Places ([RestaurantCardInfo.isPlaceDetailLoaded]); hidden once the Places check is older than an hour (it would be stale). */
internal fun RestaurantCardInfo.openStatusUi(nowMillis: Long): OpenStatusUi? {
    if (!isPlaceDetailLoaded) return null
    val open = isOpenNow ?: return null
    if (!OpeningHoursFormatter.isFresh(openingCheckedAtMillis, nowMillis)) return null
    return OpenStatusUi(isOpen = open, label = openingStatusText ?: if (open) "營業中" else "休息中")
}

/** 「要轉車」 / 「離站較遠」 only when the user asked for a transit constraint and this place misses it. */
internal fun RestaurantCardInfo.transitConstraintNote(): String? {
    if (meetsTransitConstraints != false) return null
    val hint = transit
    return if (hint != null && hint.transfers > 0) "要轉車" else "離站較遠"
}

/** Prefers the real Google rating; falls back to the AI estimate. */
internal fun RestaurantCardInfo.ratingLabel(): String? =
    (googleRating ?: rating)?.let { "${(it * 10).roundToInt() / 10.0}" }

/** Maps failures to warm Cantonese copy for the error banner. */
internal fun Throwable.toUserMessage(): String =
    (this as? ChatError)?.userMessage ?: "出咗啲意外，請再試一次。"
