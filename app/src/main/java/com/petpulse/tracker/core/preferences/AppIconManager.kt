package com.petpulse.tracker.core.preferences

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.petpulse.tracker.R

object AppIconManager {

    @DrawableRes
    fun previewDrawableRes(option: AppIconOption): Int = when (option) {
        AppIconOption.BASE -> R.drawable.app_icon_preview_base
        AppIconOption.DOG -> R.drawable.app_icon_preview_dog
        AppIconOption.CAT -> R.drawable.app_icon_preview_cat
        AppIconOption.GUINEA_PIG -> R.drawable.app_icon_preview_guinea_pig
        AppIconOption.RAT -> R.drawable.app_icon_preview_rat
        AppIconOption.PARROT -> R.drawable.app_icon_preview_parrot
        AppIconOption.RABBIT -> R.drawable.app_icon_preview_rabbit
        AppIconOption.HAMSTER -> R.drawable.app_icon_preview_hamster
        AppIconOption.DOG_CAT -> R.drawable.app_icon_preview_dog_cat
        AppIconOption.RAT_GUINEA_PIG -> R.drawable.app_icon_preview_rat_guinea_pig
    }

    /**
     * Switches the active launcher activity-alias without killing the app.
     * Enables the target alias before disabling others so the launcher never loses the app entry.
     */
    fun applyLauncherIcon(context: Context, target: AppIconOption) {
        val pm = context.packageManager
        val pkg = context.packageName

        val targetComponent = ComponentName(pkg, target.aliasClassName)
        if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        for (option in AppIconOption.entries) {
            if (option == target) continue
            val component = ComponentName(pkg, option.aliasClassName)
            if (pm.getComponentEnabledSetting(component) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
