package com.pulsevault.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        DailySnapshotEntity::class,
        DailyScoreEntity::class,
        WaterIntakeEntity::class,
        FoodLogEntity::class,
        JournalEntryEntity::class,
        NutritionProfileEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class PulseVaultDatabase : RoomDatabase() {

    abstract fun pulseVaultDao(): PulseVaultDao

    companion object {
        internal const val DB_NAME = "pulsevault_encrypted.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_snapshots ADD COLUMN hourlyStepsJson TEXT")
                db.execSQL("ALTER TABLE daily_snapshots ADD COLUMN hrWaveformJson TEXT")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `water_intake_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT NOT NULL, `amountMl` INTEGER NOT NULL, `loggedEpochMs` INTEGER NOT NULL, `source` TEXT NOT NULL)"
                )
                db.execSQL("ALTER TABLE daily_snapshots ADD COLUMN healthConnectWaterMl INTEGER")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `food_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateIso` TEXT NOT NULL, `dateEpochDay` INTEGER NOT NULL, `mealType` TEXT NOT NULL, `name` TEXT NOT NULL, `calories` INTEGER NOT NULL, `proteinG` REAL NOT NULL, `carbsG` REAL NOT NULL, `fatG` REAL NOT NULL, `servingLabel` TEXT, `timestampMs` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_food_logs_dateIso` ON `food_logs` (`dateIso`)"
                )
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `journal_entries` (`dateIso` TEXT NOT NULL, `caffeineAfter2Pm` INTEGER NOT NULL, `lateMeal` INTEGER NOT NULL, `alcohol` INTEGER NOT NULL, `creatine` INTEGER NOT NULL, `coldExposure` INTEGER NOT NULL, `eveningStretch` INTEGER NOT NULL, `updatedEpochMs` INTEGER NOT NULL, PRIMARY KEY(`dateIso`))"
                )
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `nutrition_profile` (`id` INTEGER NOT NULL, `sex` TEXT NOT NULL, `ageYears` INTEGER, `heightCm` REAL, `weightKg` REAL, `activityLevel` TEXT NOT NULL, `goal` TEXT NOT NULL, `useManualTargets` INTEGER NOT NULL, `manualCaloriesKcal` INTEGER NOT NULL, `manualProteinG` INTEGER NOT NULL, `manualCarbsG` INTEGER NOT NULL, `manualFatG` INTEGER NOT NULL, `proteinPct` INTEGER NOT NULL, `carbsPct` INTEGER NOT NULL, `fatPct` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        @Volatile
        private var instance: PulseVaultDatabase? = null

        fun getInstance(context: Context): PulseVaultDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        @Synchronized
        fun resetCorruptedDatabase(context: Context) {
            val appContext = context.applicationContext
            runCatching { instance?.close() }
            instance = null
            appContext.deleteDatabase(DB_NAME)
            DatabaseKeyManager(appContext).resetKeyAndMetadata()
        }

        private fun buildDatabase(appContext: Context): PulseVaultDatabase {
            System.loadLibrary("sqlcipher")
            val keyManager = DatabaseKeyManager(appContext)
            val passphrase = keyManager.getOrCreatePassphrase()
            val factory = SupportOpenHelperFactory(passphrase)

            return Room.databaseBuilder(
                appContext,
                PulseVaultDatabase::class.java,
                DB_NAME
            )
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build()
        }
    }
}
