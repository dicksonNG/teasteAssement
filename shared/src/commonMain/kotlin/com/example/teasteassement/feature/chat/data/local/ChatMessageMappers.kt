package com.example.teasteassement.feature.chat.data.local

import com.example.teasteassement.feature.chat.domain.model.ChatMessage
import com.example.teasteassement.feature.chat.domain.model.MessageAuthor
import com.example.teasteassement.feature.chat.domain.model.PlaceReview
import com.example.teasteassement.feature.chat.domain.model.RestaurantCardInfo
import com.example.teasteassement.feature.chat.domain.model.HintMode
import com.example.teasteassement.feature.chat.domain.model.TransitHint
import com.example.teasteassement.feature.transit.domain.model.EstimateSource
import com.example.teasteassement.feature.transit.domain.model.TransitLine
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val restaurantListSerializer = ListSerializer(RestaurantCardJson.serializer())

internal fun ChatMessageEntity.toDomain(json: Json): ChatMessage = ChatMessage(
    id = id,
    author = MessageAuthor.entries.firstOrNull { it.name == author } ?: MessageAuthor.ASSISTANT,
    text = text,
    restaurants = restaurantsToDomain(json),
    timestampMillis = timestampMillis,
)

internal fun ChatMessage.toEntity(json: Json): ChatMessageEntity = ChatMessageEntity(
    id = id,
    author = author.name,
    text = text,
    restaurantsJson = json.encodeToString(restaurantListSerializer, restaurants.map { it.toJson() }),
    timestampMillis = timestampMillis,
)

internal fun ChatMessageEntity.restaurantsToDomain(json: Json): List<RestaurantCardInfo> =
    runCatching { json.decodeFromString(restaurantListSerializer, restaurantsJson) }
        .getOrDefault(emptyList())
        .map { it.toDomain() }

internal fun RestaurantCardJson.toDomain(): RestaurantCardInfo = RestaurantCardInfo(
    name = name,
    cuisine = cuisine,
    district = district,
    address = address,
    priceRange = priceRange,
    rating = rating,
    signatureDishes = signatureDishes,
    reviewSummary = reviewSummary,
    reason = reason,
    latitude = latitude,
    longitude = longitude,
    isAddressVerified = isAddressVerified,
    photoUrls = photoUrls,
    googleRating = googleRating,
    googleRatingCount = googleRatingCount,
    googlePriceLevel = googlePriceLevel,
    websiteUri = websiteUri,
    phoneNumber = phoneNumber,
    reviews = reviews.map { PlaceReview(it.authorName, it.rating, it.text, it.relativeTime) },
    isOpenNow = isOpenNow,
    openingStatusText = openingStatusText,
    weeklyHours = weeklyHours,
    openingCheckedAtMillis = openingCheckedAtMillis,
    distanceText = distanceText,
    transit = transit?.toDomain(),
    meetsTransitConstraints = meetsTransitConstraints,
    isPlaceDetailLoaded = isPlaceDetailLoaded,
)

internal fun RestaurantCardInfo.toJson(): RestaurantCardJson = RestaurantCardJson(
    name = name,
    cuisine = cuisine,
    district = district,
    address = address,
    priceRange = priceRange,
    rating = rating,
    signatureDishes = signatureDishes,
    reviewSummary = reviewSummary,
    reason = reason,
    latitude = latitude,
    longitude = longitude,
    isAddressVerified = isAddressVerified,
    photoUrls = photoUrls,
    googleRating = googleRating,
    googleRatingCount = googleRatingCount,
    googlePriceLevel = googlePriceLevel,
    websiteUri = websiteUri,
    phoneNumber = phoneNumber,
    reviews = reviews.map { PlaceReviewJson(it.authorName, it.rating, it.text, it.relativeTime) },
    isOpenNow = isOpenNow,
    openingStatusText = openingStatusText,
    weeklyHours = weeklyHours,
    openingCheckedAtMillis = openingCheckedAtMillis,
    distanceText = distanceText,
    transit = transit?.toJson(),
    meetsTransitConstraints = meetsTransitConstraints,
    isPlaceDetailLoaded = isPlaceDetailLoaded,
)

private fun TransitHintJson.toDomain() = TransitHint(
    text = text,
    stationText = stationText,
    totalMinutes = totalMinutes,
    transfers = transfers,
    lines = lines.mapNotNull { name -> TransitLine.entries.firstOrNull { it.name == name } },
    source = EstimateSource.entries.firstOrNull { it.name == source } ?: EstimateSource.OFFLINE_SKYTRAIN,
    mode = HintMode.entries.firstOrNull { it.name == mode } ?: HintMode.RIDE,
    originLabel = originLabel,
)

private fun TransitHint.toJson() = TransitHintJson(
    text = text,
    stationText = stationText,
    totalMinutes = totalMinutes,
    transfers = transfers,
    lines = lines.map { it.name },
    source = source.name,
    mode = mode.name,
    originLabel = originLabel,
)
