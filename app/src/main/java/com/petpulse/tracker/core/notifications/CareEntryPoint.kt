package com.petpulse.tracker.core.notifications

import com.petpulse.tracker.core.database.CareDao
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.PetDao
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import com.petpulse.tracker.core.sync.AutoSyncScheduler
import com.petpulse.tracker.core.sync.SyncEngine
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
    fun syncEngine(): SyncEngine
    fun autoSyncScheduler(): AutoSyncScheduler
    fun accountSessionStore(): AccountSessionStore
    fun userPreferencesRepository(): UserPreferencesRepository
}
