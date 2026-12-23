package com.petpulse.tracker.core.notifications

import com.petpulse.tracker.core.database.CareDao
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.PetDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CareEntryPoint {
    fun petDao(): PetDao
    fun careDao(): CareDao
    fun careRepository(): CareRepository
    fun reminderScheduler(): ReminderScheduler
}
