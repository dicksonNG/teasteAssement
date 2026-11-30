package com.example.teasteassement.feature.chat.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chat_messages",
    indices = [Index("timestamp_millis")],
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** [com.example.teasteassement.feature.chat.domain.model.MessageAuthor] name. */
    val author: String,
    val text: String,
    /** JSON array of [RestaurantCardJson]; empty array when none. */
    @ColumnInfo(name = "restaurants_json") val restaurantsJson: String,
    @ColumnInfo(name = "timestamp_millis") val timestampMillis: Long,
)
