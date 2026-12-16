package com.example.teasteassement.core.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.example.teasteassement.feature.profile.data.local.FriendProfileDao
import com.example.teasteassement.feature.profile.data.local.FriendProfileEntity
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.example.teasteassement.feature.booking.data.local.BookingRecordDao
import com.example.teasteassement.feature.booking.data.local.BookingRecordEntity
import com.example.teasteassement.feature.chat.data.local.ChatMessageDao
import com.example.teasteassement.feature.chat.data.local.ChatMessageEntity
import kotlin.coroutines.CoroutineContext

const val APP_DATABASE_NAME = "taste_assistant.db"

@Database(
    entities = [ChatMessageEntity::class, BookingRecordEntity::class, FriendProfileEntity::class],
    // v2: booking_records (no migration from v1: dev builds were wiped).
    // v3: friend_profiles, added by a real Migration so chat + booking history survive the update.
    version = 3,
    exportSchema = true,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao

    abstract fun bookingRecordDao(): BookingRecordDao

    abstract fun friendProfileDao(): FriendProfileDao
}

/** v2 → v3: adds the friends' taste cards table. SQL matches schemas/…/3.json exactly. */
internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `friend_profiles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`nickname` TEXT NOT NULL, `profile_token` TEXT NOT NULL, `updated_at_millis` INTEGER NOT NULL)",
        )
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_friend_profiles_nickname` ON `friend_profiles` (`nickname`)",
        )
    }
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
    .addMigrations(MIGRATION_2_3)
    // Safety net only for schema bumps that have no Migration (e.g. v1 → v2 dev builds).
    .fallbackToDestructiveMigration(dropAllTables = true)
    .build()
