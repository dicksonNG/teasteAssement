package com.example.teasteassement.feature.transit.domain

import com.example.teasteassement.feature.chat.domain.model.HintMode
import com.example.teasteassement.feature.chat.domain.model.TransitHint
import com.example.teasteassement.feature.transit.domain.model.TransitConstraints

object TransitConstraintRanker {
    /** null = unknown (no hint). Every requested constraint must hold for true. */
    fun meets(hint: TransitHint?, constraints: TransitConstraints): Boolean? {
        if (hint == null) return null
        if (constraints.nearSkyTrain && hint.stationText == null) return false
        if (constraints.noTransfer && hint.transfers > 0) return false
        constraints.maxMinutes?.let {
            // A station-only hint's totalMinutes is just the walk to the station, not the trip: unknown.
            if (hint.mode == HintMode.STATION_ONLY) return null
            if (hint.totalMinutes > it) return false
        }
        return true
    }

    /** Stable: satisfied first, then unknown, then not satisfied. Never drops items. */
    fun <T> rank(items: List<T>, hintOf: (T) -> TransitHint?, constraints: TransitConstraints): List<T> {
        if (constraints.isEmpty) return items
        return items.sortedBy { item ->
            when (meets(hintOf(item), constraints)) {
                true -> 0
                null -> 1
                false -> 2
            }
        }
    }
}
