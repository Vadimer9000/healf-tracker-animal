package com.petpulse.tracker

import android.app.Application
import com.petpulse.tracker.core.notifications.FoodAutoDeductWorker
import com.petpulse.tracker.core.notifications.NotificationChannels
import com.petpulse.tracker.core.notifications.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class PetPulseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        ReminderScheduler.schedulePeriodicWork(this)
        FoodAutoDeductWorker.schedulePeriodicWork(this)
    }
}
