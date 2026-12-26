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
        .addMigrations(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14
        )
        .build()

    @Provides
    @Singleton
    fun providePetDao(database: PetPulseDatabase): PetDao = database.petDao()

    @Provides
    @Singleton
    fun provideVitalsDao(database: PetPulseDatabase): VitalsDao = database.vitalsDao()

    @Provides
    @Singleton
    fun provideCareDao(database: PetPulseDatabase): CareDao = database.careDao()

    @Provides
    @Singleton
    fun provideClinicDao(database: PetPulseDatabase): ClinicDao = database.clinicDao()

    @Provides
    @Singleton
    fun provideSyncAndAiDao(database: PetPulseDatabase): SyncAndAiDao = database.syncAndAiDao()

    @Provides
    @Singleton
    fun provideAiChatDao(database: PetPulseDatabase): AiChatDao = database.aiChatDao()

    @Provides
    @Singleton
    fun provideCustomMetricDao(database: PetPulseDatabase): CustomMetricDao =
        database.customMetricDao()

    @Provides
    @Singleton
    fun provideCustomMetricRepository(dao: CustomMetricDao): CustomMetricRepository =
        CustomMetricRepositoryImpl(dao)

    @Provides
    @Singleton
    fun provideAiChatRepository(aiChatDao: AiChatDao): AiChatRepository =
        AiChatRepositoryImpl(aiChatDao)

    @Provides
    @Singleton
    fun providePetRepository(
        petDao: PetDao,
        rescheduler: ReminderRescheduler
    ): PetRepository = PetRepositoryImpl(petDao = petDao, rescheduler = rescheduler)

    @Provides
    @Singleton
    fun provideVitalsRepository(
        vitalsDao: VitalsDao,
        petDao: PetDao
    ): VitalsRepository = VitalsRepositoryImpl(vitalsDao = vitalsDao, petDao = petDao)

    @Provides
    @Singleton
    fun provideCareRepository(
        careDao: CareDao,
        rescheduler: ReminderRescheduler,
        database: PetPulseDatabase
    ): CareRepository = CareRepositoryImpl(
        careDao = careDao,
        rescheduler = rescheduler,
        database = database
    )

    @Provides
    @Singleton
    fun provideClinicRepository(
        clinicDao: ClinicDao
    ): ClinicRepository = ClinicRepositoryImpl(clinicDao = clinicDao)
}
