package com.marting94.registrobebe

internal enum class LockDelay(val minutes: Int, val label: String) {
    IMMEDIATE(0, "Inmediato"), ONE(1, "1 min"), FIVE(5, "5 min"), FIFTEEN(15, "15 min");

    companion object {
        // Only a missing setting or an explicit opt-out opens the app without verification.
        fun stored(value: String?): LockDelay? = when (value) {
            null, "off" -> null
            else -> entries.firstOrNull { it.minutes.toString() == value } ?: IMMEDIATE
        }
    }
}

// Never serialize a session. A new process must authenticate even during a grace period.
internal data class AppAccess(
    val delay: LockDelay?,
    val unlocked: Boolean = delay == null,
    private val leftAt: Long? = null
) {
    val protected get() = delay != null

    fun leave(elapsed: Long): AppAccess = when {
        !protected || !unlocked || leftAt != null -> this
        delay == LockDelay.IMMEDIATE -> lock()
        else -> copy(leftAt = elapsed)
    }

    fun returnAt(elapsed: Long): AppAccess {
        val since = leftAt ?: return this
        val limit = delay?.minutes?.times(MINUTE) ?: return this
        return if (elapsed < since || elapsed - since >= limit) lock() else copy(leftAt = null)
    }

    fun lock() = AppAccess(delay)
    fun verified() = AppAccess(delay, unlocked = true)
}
