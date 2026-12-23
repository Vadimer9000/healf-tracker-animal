package com.petpulse.tracker.core.notifications

import com.petpulse.tracker.core.database.ReminderRescheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationsModule {
    @Binds
    @Singleton
    abstract fun bindReminderRescheduler(impl: ReminderScheduler): ReminderRescheduler
}
