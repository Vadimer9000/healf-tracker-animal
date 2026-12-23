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
        SymptomLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(PetConverters::class)
abstract class PetPulseDatabase : RoomDatabase() {
    abstract fun petDao(): PetDao
    abstract fun vitalsDao(): VitalsDao

    companion object {
        const val DATABASE_NAME = "petpulse_local.db"
    }
}
