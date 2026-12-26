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

val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vet_clinics` (
                `uuid` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `city` TEXT NOT NULL,
                `address` TEXT,
                `phone` TEXT,
                `workingHours` TEXT,
                `is24Hours` INTEGER NOT NULL,
                `specializations` TEXT NOT NULL,
                `osmId` TEXT,
                `latitude` REAL,
                `longitude` REAL,
                `isFavorite` INTEGER NOT NULL,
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
            "CREATE INDEX IF NOT EXISTS `index_vet_clinics_city` ON `vet_clinics` (`city`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vet_doctors` (
                `uuid` TEXT NOT NULL,
                `clinicUuid` TEXT,
                `fullName` TEXT NOT NULL,
                `specialization` TEXT NOT NULL,
                `phone` TEXT,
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
            "CREATE INDEX IF NOT EXISTS `index_vet_doctors_clinicUuid` ON `vet_doctors` (`clinicUuid`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vet_visits` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `episodeUuid` TEXT,
                `clinicUuid` TEXT,
                `doctorUuid` TEXT,
                `visitedAt` INTEGER NOT NULL,
                `reason` TEXT NOT NULL,
                `diagnosis` TEXT,
                `prescriptionSummary` TEXT,
                `weightGramsAtVisit` REAL,
                `tempCelsiusAtVisit` REAL,
                `costAmount` REAL,
                `attachmentPaths` TEXT NOT NULL,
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
            "CREATE INDEX IF NOT EXISTS `index_vet_visits_petUuid` ON `vet_visits` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_vet_visits_visitedAt` ON `vet_visits` (`visitedAt`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `city_clinic_cache` (
                `osmId` TEXT NOT NULL,
                `cityKey` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `address` TEXT,
                `phone` TEXT,
                `workingHours` TEXT,
                `is24Hours` INTEGER NOT NULL,
                `latitude` REAL,
                `longitude` REAL,
                `fetchedAt` INTEGER NOT NULL,
                PRIMARY KEY(`osmId`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_city_clinic_cache_cityKey` ON `city_clinic_cache` (`cityKey`)"
        )
    }
}

val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `synced_file_mappings` (
                `localPath` TEXT NOT NULL,
                `remoteFileId` TEXT NOT NULL,
                `sha256` TEXT NOT NULL,
                `syncedAt` INTEGER NOT NULL,
                PRIMARY KEY(`localPath`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_synced_file_mappings_remoteFileId` ON `synced_file_mappings` (`remoteFileId`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_analysis_records` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `summary` TEXT NOT NULL,
                `responseJson` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_analysis_records_petUuid` ON `ai_analysis_records` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_analysis_records_createdAt` ON `ai_analysis_records` (`createdAt`)"
        )
    }
}

val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `food_profiles` ADD COLUMN `isTemporary` INTEGER NOT NULL DEFAULT 0"
        )
        db.execSQL(
            "ALTER TABLE `food_profiles` ADD COLUMN `overridesFoodUuid` TEXT"
        )
        db.execSQL(
            "ALTER TABLE `food_profiles` ADD COLUMN `endDateEpochDay` INTEGER"
        )
        db.execSQL(
            "ALTER TABLE `food_profiles` ADD COLUMN `episodeUuid` TEXT"
        )
        db.execSQL(
            "ALTER TABLE `food_profiles` ADD COLUMN `autoDeductEnabled` INTEGER NOT NULL DEFAULT 1"
        )
        db.execSQL(
            "ALTER TABLE `food_profiles` ADD COLUMN `autoDeductBufferMinutes` INTEGER NOT NULL DEFAULT 60"
        )
        db.execSQL(
            "ALTER TABLE `task_action_logs` ADD COLUMN `actualAmountGrams` REAL"
        )
        db.execSQL(
            "ALTER TABLE `task_action_logs` ADD COLUMN `portionFraction` REAL"
        )
        db.execSQL(
            "ALTER TABLE `task_action_logs` ADD COLUMN `isAutoLogged` INTEGER NOT NULL DEFAULT 0"
        )
    }
}

val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_chat_threads` (
                `uuid` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `isPinned` INTEGER NOT NULL,
                `isChangeLog` INTEGER NOT NULL,
                `lastMessagePreview` TEXT,
                `createdByUserId` TEXT,
                `createdByName` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_chat_threads_isPinned_updatedAt` ON `ai_chat_threads` (`isPinned`, `updatedAt`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_chat_messages` (
                `uuid` TEXT NOT NULL,
                `threadUuid` TEXT NOT NULL,
                `role` TEXT NOT NULL,
                `authorUserId` TEXT,
                `authorName` TEXT,
                `text` TEXT NOT NULL,
                `transcript` TEXT,
                `audioPath` TEXT,
                `audioDurationMs` INTEGER,
                `attachmentPaths` TEXT NOT NULL,
                `attachmentNames` TEXT NOT NULL,
                `proposedActionsJson` TEXT,
                `appliedActionIdsJson` TEXT,
                `warningsJson` TEXT,
                `questionsJson` TEXT,
                `disclaimer` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_chat_messages_threadUuid_createdAt` ON `ai_chat_messages` (`threadUuid`, `createdAt`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_change_logs` (
                `uuid` TEXT NOT NULL,
                `threadUuid` TEXT,
                `messageUuid` TEXT,
                `petUuid` TEXT,
                `petName` TEXT,
                `entityType` TEXT NOT NULL,
                `recordUuid` TEXT NOT NULL,
                `operation` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `summary` TEXT NOT NULL,
                `previousPayloadJson` TEXT,
                `appliedPayloadJson` TEXT,
                `authorUserId` TEXT,
                `authorName` TEXT,
                `isReverted` INTEGER NOT NULL,
                `revertedAt` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_change_logs_createdAt` ON `ai_change_logs` (`createdAt`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_change_logs_petUuid` ON `ai_change_logs` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_change_logs_recordUuid` ON `ai_change_logs` (`recordUuid`)"
        )
    }
}

val MIGRATION_7_8: Migration = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `custom_metrics` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `unit` TEXT NOT NULL,
                `normalMin` REAL,
                `normalMax` REAL,
                `decimals` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL,
                `syncStatus` TEXT NOT NULL,
                PRIMARY KEY(`uuid`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_custom_metrics_petUuid` ON `custom_metrics` (`petUuid`)"
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `custom_metric_records` (
                `uuid` TEXT NOT NULL,
                `petUuid` TEXT NOT NULL,
                `metricUuid` TEXT NOT NULL,
                `value` REAL NOT NULL,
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
            "CREATE INDEX IF NOT EXISTS `index_custom_metric_records_petUuid` ON `custom_metric_records` (`petUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_custom_metric_records_metricUuid` ON `custom_metric_records` (`metricUuid`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_custom_metric_records_recordedAt` ON `custom_metric_records` (`recordedAt`)"
        )
    }
}

val MIGRATION_8_9: Migration = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `custom_metrics` ADD COLUMN `isEnabled` INTEGER NOT NULL DEFAULT 1"
        )
    }
}

val MIGRATION_9_10: Migration = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `vet_visits` ADD COLUMN `clinicName` TEXT")
        db.execSQL("ALTER TABLE `vet_visits` ADD COLUMN `doctorName` TEXT")
        db.execSQL("ALTER TABLE `vet_visits` ADD COLUMN `doctorSchedule` TEXT")
        db.execSQL("ALTER TABLE `vet_visits` ADD COLUMN `doctorPhone` TEXT")
    }
}

val MIGRATION_10_11: Migration = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `ai_chat_messages` ADD COLUMN `verificationJson` TEXT")
    }
}

val MIGRATION_11_12: Migration = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `preventative_records` ADD COLUMN `reminderLeadDaysCsv` TEXT")
        db.execSQL("ALTER TABLE `preventative_records` ADD COLUMN `reminderTimeMinutes` INTEGER")
        db.execSQL("ALTER TABLE `preventative_records` ADD COLUMN `clinicBookingEnabled` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `vet_visits` ADD COLUMN `reminderLeadDaysCsv` TEXT")
        db.execSQL("ALTER TABLE `vet_visits` ADD COLUMN `reminderTimeMinutes` INTEGER")
    }
}

val MIGRATION_12_13: Migration = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `pets` ADD COLUMN `targetWeightMinGrams` REAL")
        db.execSQL("ALTER TABLE `pets` ADD COLUMN `targetWeightMaxGrams` REAL")
    }
}

val MIGRATION_13_14: Migration = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `pets` ADD COLUMN `ownerUserId` TEXT")
    }
}
