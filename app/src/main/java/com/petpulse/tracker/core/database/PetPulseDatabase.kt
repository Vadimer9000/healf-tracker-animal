package com.petpulse.tracker.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [PetEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(PetConverters::class)
abstract class PetPulseDatabase : RoomDatabase() {
    abstract fun petDao(): PetDao

    companion object {
        const val DATABASE_NAME = "petpulse_local.db"
    }
}
