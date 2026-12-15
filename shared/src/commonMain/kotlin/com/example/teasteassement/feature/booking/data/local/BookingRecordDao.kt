package com.example.teasteassement.feature.booking.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookingRecordDao {
    @Insert
    suspend fun insert(entity: BookingRecordEntity): Long

    /** Bookings by reservation time (falling back to when they were made), newest first. */
    @Query("SELECT * FROM booking_records ORDER BY COALESCE(scheduled_epoch_millis, created_at_millis) DESC, id DESC")
    fun observeAllOrderedByDate(): Flow<List<BookingRecordEntity>>

    @Query("DELETE FROM booking_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}
