package com.islandsurvival.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlayerEntity::class,
        FocusSessionEntity::class,
        BlockedAppEntity::class,
        FocusEventEntity::class,
        BuildingEntity::class,
        TileEntity::class,
        LedgerEntity::class,
        InventoryEntity::class,
    ],
    version = 10,
    exportSchema = true,
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun dao(): GameDao

    companion object {
        @Volatile private var instance: GameDatabase? = null

        /** v9 → v10: permanent max HP and hunger cap bonuses from the monthly pass. */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `player` ADD COLUMN `maxHpBonus` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `hungerCapBonus` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v8 → v9: stalls earn coins into a till. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `player` ADD COLUMN `harvestCoins` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v7 → v8: focus sessions carry an optional tag (讀書, 工作, …). */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `focus_session` ADD COLUMN `tag` TEXT")
            }
        }

        /** v6 → v7: buildings can face left or right. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `building` ADD COLUMN `flipped` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v5 → v6: buff items. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `player` ADD COLUMN `buffs` TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v4 → v5: membership, rest-ticket hunger pause, Monday mine, coin boosts. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `player` ADD COLUMN `subscriptionUntilMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `restUntilMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `mineDate` TEXT")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `mineMinutes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `coinBoosts` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3 → v4: diamonds and hunger; the world has no edge, so only owned tiles are kept. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `player` ADD COLUMN `diamonds` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `hunger` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `hungerAtMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `starveCarryMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("DELETE FROM `tile` WHERE `owned` = 0")
            }
        }

        /** v2 → v3: territory. Existing tiles stay owned; existing players get 3 flags. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tile` ADD COLUMN `owned` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `expansionFlags` INTEGER NOT NULL DEFAULT 3")
            }
        }

        /** v1 → v2: daily goal + streak columns, inventory table. Keeps every island. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `player` ADD COLUMN `dailyGoalMinutes` INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `focusMinutesToday` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `streakCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `bestStreak` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `restTickets` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `player` ADD COLUMN `streakDate` TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `inventory` (`type` TEXT NOT NULL, `count` INTEGER NOT NULL, " +
                        "`obtainedTotal` INTEGER NOT NULL, PRIMARY KEY(`type`))",
                )
            }
        }

        fun get(context: Context): GameDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, GameDatabase::class.java, if (com.islandsurvival.app.domain.Exp.on) "exp.db" else "island.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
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
