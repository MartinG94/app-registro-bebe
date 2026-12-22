package com.marting94.registrobebe

import java.time.LocalDate

internal enum class WelcomeStep { INTRO, PROFILE, FEATURES, REMINDERS }

internal data class WelcomeDraft(
    val step: WelcomeStep = WelcomeStep.INTRO,
    val name: String = "",
    val birth: LocalDate? = null,
    val features: Features = Features(),
    val reminders: Boolean = false,
    val sleepNotice: Boolean = false,
    val backupDays: Int = 0,
    val minimum: String = Profile().minMinutes.toString(),
    val maximum: String = Profile().maxMinutes.toString()
) {
    val validInterval: Boolean get() {
        if (!features.plan) return true
        val lower = minimum.toIntOrNull() ?: return false
        val upper = maximum.toIntOrNull() ?: return false
        return lower in 1..1440 && upper in lower..1440
    }

    fun back() = copy(step = when (step) {
        WelcomeStep.INTRO, WelcomeStep.PROFILE -> WelcomeStep.INTRO
        WelcomeStep.FEATURES -> WelcomeStep.PROFILE
        WelcomeStep.REMINDERS -> WelcomeStep.FEATURES
    })

    // Only the last step commits the draft. A permission or feature may have changed since selection.
    fun applyTo(data: Journal, notifications: Boolean, backupNotifications: Boolean): Journal {
        require(validInterval && backupDays in listOf(0, 7, 30))
        val profile = data.profile
        return data.copy(profile = profile.copy(
            name = name.trim(), birth = birth?.toString().orEmpty(), features = features,
            minMinutes = if (features.plan) minimum.toInt() else profile.minMinutes,
            maxMinutes = if (features.plan) maximum.toInt() else profile.maxMinutes,
            reminders = notifications && features.plan && reminders,
            sleepNotice = notifications && Feature.SLEEP in features && sleepNotice,
            backupDays = if (notifications && backupNotifications) backupDays else 0
        ))
    }
}
