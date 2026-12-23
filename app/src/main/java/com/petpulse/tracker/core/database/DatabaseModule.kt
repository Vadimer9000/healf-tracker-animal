package com.petpulse.tracker.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun providePetPulseDatabase(
        @ApplicationContext context: Context
    ): PetPulseDatabase = Room.databaseBuilder(
        context,
        PetPulseDatabase::class.java,
        PetPulseDatabase.DATABASE_NAME
    )
        .addMigrations(MIGRATION_1_2)
        .build()

    @Provides
    @Singleton
    fun providePetDao(database: PetPulseDatabase): PetDao = database.petDao()

    @Provides
    @Singleton
    fun provideVitalsDao(database: PetPulseDatabase): VitalsDao = database.vitalsDao()

    @Provides
    @Singleton
    fun providePetRepository(petDao: PetDao): PetRepository = PetRepositoryImpl(petDao)

    @Provides
    @Singleton
    fun provideVitalsRepository(
        vitalsDao: VitalsDao,
        petDao: PetDao
    ): VitalsRepository = VitalsRepositoryImpl(vitalsDao = vitalsDao, petDao = petDao)
}
