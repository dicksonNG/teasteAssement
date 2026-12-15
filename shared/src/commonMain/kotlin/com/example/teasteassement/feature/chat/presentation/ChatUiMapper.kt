package com.example.teasteassement.feature.chat.presentation

import com.example.teasteassement.feature.chat.domain.model.ChatError
import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.model.bookingOption
import kotlin.math.roundToInt

internal fun ChatMessage.toUi(): ChatMessageUi = ChatMessageUi(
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
        )
    },
)

/** Prefers the real Google rating; falls back to the AI estimate. */
internal fun RestaurantCardInfo.ratingLabel(): String? =
    (googleRating ?: rating)?.let { "★ ${(it * 10).roundToInt() / 10.0}" }

/** Maps failures to warm Cantonese copy for the error banner. */
internal fun Throwable.toUserMessage(): String =
    (this as? ChatError)?.userMessage ?: "出咗啲意外，請再試一次。"
