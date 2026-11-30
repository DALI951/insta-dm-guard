package com.dali951.instadmguard.core

data class GuardSettings(
    val masterEnabled: Boolean = true,
    val pauseUntilEpochMs: Long = 0L,
    val visualShieldEnabled: Boolean = true,
    val allowSingleDmMedia: Boolean = false,
    val impulseFrictionEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val blockedCount: Int = 0
) {
    fun isPausedAt(nowEpochMs: Long): Boolean = pauseUntilEpochMs > nowEpochMs

    fun isProtectionActiveAt(nowEpochMs: Long): Boolean = masterEnabled && !isPausedAt(nowEpochMs)
}
