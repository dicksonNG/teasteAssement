package com.example.teasteassement.core.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.teasteassement.feature.chat.data.local.ChatMessageDao
import com.example.teasteassement.feature.chat.data.local.ChatMessageEntity
import kotlin.coroutines.CoroutineContext

const val APP_DATABASE_NAME = "taste_assistant.db"

@Database(
    entities = [ChatMessageEntity::class],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao
}

// Room's KSP processor generates the `actual` implementations.
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** Finishes a platform-specific [builder] with the shared driver and query context. */
fun buildAppDatabase(
    builder: RoomDatabase.Builder<AppDatabase>,
    queryContext: CoroutineContext,
): AppDatabase = builder
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(queryContext)
    // Dev-friendly: any future schema bump without a Migration wipes chat history instead of crashing.
    .fallbackToDestructiveMigration(dropAllTables = true)
    .build()
