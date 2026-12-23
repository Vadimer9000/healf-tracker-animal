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

val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `treatment_episodes` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `diagnosisNote` TEXT,
                `status` TEXT NOT NULL,
                `startedAt` INTEGER NOT NULL,
                `endedAt` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_treatment_episodes_petUuid` ON `treatment_episodes` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_treatment_episodes_status` ON `treatment_episodes` (`status`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `medication_schedules` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `episodeUuid` TEXT,
                `medicationName` TEXT NOT NULL,
                `dosageDisplay` TEXT NOT NULL,
                `dosageValue` REAL NOT NULL,
                `dosageUnitName` TEXT NOT NULL,
                `route` TEXT NOT NULL,
                `pattern` TEXT NOT NULL,
                `timesOfDayMinutes` TEXT NOT NULL,
                `intervalHours` INTEGER,
                `intervalDays` INTEGER,
                `startDateEpochDay` INTEGER NOT NULL,
                `endDateEpochDay` INTEGER,
                `priority` TEXT NOT NULL,
                `instructions` TEXT,
                `isActive` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_medication_schedules_petUuid` ON `medication_schedules` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_medication_schedules_episodeUuid` ON `medication_schedules` (`episodeUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_medication_schedules_isActive` ON `medication_schedules` (`isActive`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `preventative_records` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `brandOrVaccine` TEXT,
                `batchNumber` TEXT,
                `isRabies` INTEGER NOT NULL,
                `administeredAt` INTEGER NOT NULL,
                `nextDueDateEpochDay` INTEGER,
                `autoDewormingDaysBefore` INTEGER,
                `stickerPhotoPath` TEXT,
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
            "CREATE INDEX IF NOT EXISTS `index_preventative_records_petUuid` ON `preventative_records` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_preventative_records_type` ON `preventative_records` (`type`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_preventative_records_nextDueDateEpochDay` ON `preventative_records` (`nextDueDateEpochDay`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `food_profiles` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `brandName` TEXT NOT NULL,
                `flavorOrType` TEXT,
                `dailyAmount` REAL NOT NULL,
                `amountUnit` TEXT NOT NULL,
                `feedingsPerDay` INTEGER NOT NULL,
                `feedingTimesMinutes` TEXT NOT NULL,
                `isCurrent` INTEGER NOT NULL,
                `packWeightGrams` REAL,
                `remainingGrams` REAL,
                `lowStockAlertDays` INTEGER NOT NULL,
                `reaction` TEXT NOT NULL,
                `forbiddenFoodsNote` TEXT,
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
            "CREATE INDEX IF NOT EXISTS `index_food_profiles_petUuid` ON `food_profiles` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_food_profiles_isCurrent` ON `food_profiles` (`isCurrent`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `food_transitions` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `fromFoodName` TEXT NOT NULL,
                `toFoodName` TEXT NOT NULL,
                `startDateEpochDay` INTEGER NOT NULL,
                `durationDays` INTEGER NOT NULL,
                `dailyTotalGrams` REAL,
                `isActive` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_food_transitions_petUuid` ON `food_transitions` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_food_transitions_isActive` ON `food_transitions` (`isActive`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `task_action_logs` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `occurrenceKey` TEXT NOT NULL,
                `sourceType` TEXT NOT NULL,
                `sourceUuid` TEXT NOT NULL,
                `scheduledAt` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `actedAt` INTEGER NOT NULL,
                `snoozedUntil` INTEGER,
                `skipReason` TEXT,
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
            "CREATE INDEX IF NOT EXISTS `index_task_action_logs_petUuid` ON `task_action_logs` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_task_action_logs_occurrenceKey` ON `task_action_logs` (`occurrenceKey`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_task_action_logs_scheduledAt` ON `task_action_logs` (`scheduledAt`)"
        )
    }
}
