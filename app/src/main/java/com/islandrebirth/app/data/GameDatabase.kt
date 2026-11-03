package com.islandrebirth.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlayerEntity::class,
        FocusSessionEntity::class,
        BlockedAppEntity::class,
        FocusEventEntity::class,
        BuildingEntity::class,
        TileEntity::class,
        LedgerEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun dao(): GameDao

    companion object {
        @Volatile private var instance: GameDatabase? = null

        fun get(context: Context): GameDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, GameDatabase::class.java, "island.db")
                .build()
                .also { instance = it }
        }

        /** Tests get a fresh application per test; drop the cached instance. */
        @androidx.annotation.VisibleForTesting
        fun resetForTests() = synchronized(this) {
            instance?.close()
            instance = null
        }
    }
}
