package com.petpulse.tracker.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        PetEntity::class,
        WeightRecordEntity::class,
        TemperatureRecordEntity::class,
        BreathingRecordEntity::class,
        SymptomLogEntity::class,
        TreatmentEpisodeEntity::class,
        MedicationScheduleEntity::class,
        PreventativeRecordEntity::class,
        FoodProfileEntity::class,
        FoodTransitionEntity::class,
        TaskActionLogEntity::class,
        VetClinicEntity::class,
        VetDoctorEntity::class,
        VetVisitEntity::class,
        CityClinicCacheEntity::class,
        SyncedFileMappingEntity::class,
        AiAnalysisRecordEntity::class,
        AiChatThreadEntity::class,
        AiChatMessageEntity::class,
        AiChangeLogEntity::class,
        CustomMetricEntity::class,
        CustomMetricRecordEntity::class
    ],
    version = 14,
    exportSchema = false
)
@TypeConverters(PetConverters::class)
abstract class PetPulseDatabase : RoomDatabase() {
    abstract fun petDao(): PetDao
    abstract fun vitalsDao(): VitalsDao
    abstract fun careDao(): CareDao
    abstract fun clinicDao(): ClinicDao
    abstract fun syncAndAiDao(): SyncAndAiDao
    abstract fun aiChatDao(): AiChatDao
    abstract fun customMetricDao(): CustomMetricDao

    companion object {
        const val DATABASE_NAME = "petpulse_local.db"
    }
}
