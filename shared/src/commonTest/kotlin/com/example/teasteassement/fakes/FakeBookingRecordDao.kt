package com.example.teasteassement.fakes

import com.example.teasteassement.feature.booking.data.local.BookingRecordDao
import com.example.teasteassement.feature.booking.data.local.BookingRecordEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** 📘 Room DAOs are plain interfaces, so tests can use an in-memory fake instead of a database. */
class FakeBookingRecordDao : BookingRecordDao {
    val rows = MutableStateFlow<List<BookingRecordEntity>>(emptyList())
    private var nextId = 1L

    override suspend fun insert(entity: BookingRecordEntity): Long {
        val id = nextId++
        rows.update { it + entity.copy(id = id) }
        return id
    }

    override fun observeAllOrderedByDate(): Flow<List<BookingRecordEntity>> =
        rows.map { list -> list.sortedByDescending { it.scheduledEpochMillis ?: it.createdAtMillis } }

    override suspend fun deleteById(id: Long) {
        rows.update { list -> list.filterNot { it.id == id } }
    }
}
