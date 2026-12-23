package com.petpulse.tracker.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `weight_records` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `weightGrams` REAL NOT NULL,
                `recordedAt` INTEGER NOT NULL,
                `note` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_weight_records_petUuid` ON `weight_records` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_weight_records_recordedAt` ON `weight_records` (`recordedAt`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `temperature_records` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `tempCelsius` REAL NOT NULL,
                `measurementSite` TEXT NOT NULL,
                `recordedAt` INTEGER NOT NULL,
                `note` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_temperature_records_petUuid` ON `temperature_records` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_temperature_records_recordedAt` ON `temperature_records` (`recordedAt`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `breathing_records` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `breathsPerMinute` INTEGER NOT NULL,
                `durationSeconds` INTEGER NOT NULL,
                `tapCount` INTEGER NOT NULL,
                `isSleeping` INTEGER NOT NULL,
                `recordedAt` INTEGER NOT NULL,
                `note` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_breathing_records_petUuid` ON `breathing_records` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_breathing_records_recordedAt` ON `breathing_records` (`recordedAt`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `symptom_logs` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `tags` TEXT NOT NULL,
                `severity` TEXT NOT NULL,
                `description` TEXT,
                `photoPaths` TEXT NOT NULL,
                `recordedAt` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_symptom_logs_petUuid` ON `symptom_logs` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_symptom_logs_recordedAt` ON `symptom_logs` (`recordedAt`)"
        )
    }
}
