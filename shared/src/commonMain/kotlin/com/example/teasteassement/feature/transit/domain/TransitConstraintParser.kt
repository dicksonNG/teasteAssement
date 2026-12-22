package com.example.teasteassement.feature.transit.domain

import com.example.teasteassement.feature.transit.domain.model.TransitConstraints

/** Reads transit wishes out of a chat message on device (zero tokens). */
object TransitConstraintParser {
    private val nearStation = Regex("近\\s*skytrain|近車站|近站", RegexOption.IGNORE_CASE)
    private val noTransfer = Regex("唔好轉車|唔使轉車|唔想轉車")
    private val withinMinutes = Regex("(\\d{1,3})\\s*分鐘內")

    fun parse(text: String): TransitConstraints {
        val minutes = withinMinutes.findAll(text)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .firstOrNull { it in 5..120 }
        return TransitConstraints(
            nearSkyTrain = nearStation.containsMatchIn(text),
            noTransfer = noTransfer.containsMatchIn(text),
            maxMinutes = minutes,
        )
    }
}
