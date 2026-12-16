package com.example.teasteassement.feature.profile.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A friend's taste card. The preferences are stored as the same compact share token the link
 * carries ([com.example.teasteassement.feature.profile.domain.share.TasteProfileShareCodec]),
 * so there is one format to version instead of two.
 */
@Entity(
    tableName = "friend_profiles",
    indices = [Index(value = ["nickname"], unique = true)],
)
data class FriendProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nickname: String,
    @ColumnInfo(name = "profile_token") val profileToken: String,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
)
