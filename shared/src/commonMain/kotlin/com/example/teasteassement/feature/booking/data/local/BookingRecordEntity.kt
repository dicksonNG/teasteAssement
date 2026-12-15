package com.example.teasteassement.feature.booking.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "booking_records")
data class BookingRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "restaurant_name") val restaurantName: String,
    val address: String?,
    @ColumnInfo(name = "phone_number") val phoneNumber: String,
    @ColumnInfo(name = "party_size") val partySize: Int,
    @ColumnInfo(name = "date_time_text") val dateTimeText: String,
    @ColumnInfo(name = "scheduled_epoch_millis") val scheduledEpochMillis: Long?,
    @ColumnInfo(name = "customer_name") val customerName: String,
    @ColumnInfo(name = "special_notes") val specialNotes: String?,
    @ColumnInfo(name = "call_summary") val callSummary: String,
    val transcript: String?,
    @ColumnInfo(name = "is_simulated") val isSimulated: Boolean,
    @ColumnInfo(name = "created_at_millis") val createdAtMillis: Long,
)
