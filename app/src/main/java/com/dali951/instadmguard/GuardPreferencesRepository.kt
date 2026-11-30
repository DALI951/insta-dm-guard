package com.dali951.instadmguard

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dali951.instadmguard.core.GuardSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.IOException

private val Context.guardDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "insta_dm_guard_prefs"
)

object GuardPreferencesRepository {

    private val KEY_MASTER_ENABLED = booleanPreferencesKey("master_enabled")
    private val KEY_PAUSE_UNTIL_MS = longPreferencesKey("pause_until_epoch_ms")
    private val KEY_VISUAL_SHIELD = booleanPreferencesKey("visual_shield_enabled")
    private val KEY_ALLOW_SINGLE_DM_MEDIA = booleanPreferencesKey("allow_single_dm_media")
    private val KEY_IMPULSE_FRICTION = booleanPreferencesKey("impulse_friction_enabled")
    private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    private val KEY_BLOCKED_COUNT = intPreferencesKey("blocked_count")
    private val KEY_RESTRICTED_SETTINGS_ACK = booleanPreferencesKey("restricted_settings_ack")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var initialized = false

    @Volatile
    var currentSnapshot: GuardSettings = GuardSettings()
        private set

    private val _settingsFlow = MutableStateFlow(GuardSettings())
    val settingsFlow: StateFlow<GuardSettings> = _settingsFlow.asStateFlow()

    private val _restrictedSettingsAckFlow = MutableStateFlow(false)
    val restrictedSettingsAckFlow: StateFlow<Boolean> = _restrictedSettingsAckFlow.asStateFlow()

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appCtx = context.applicationContext

            // Synchronously seed initial snapshot once per process so cold-started Services/Receivers
            // never evaluate stale defaults before disk I/O completes.
            val initialPrefs = runBlocking {
                appCtx.guardDataStore.data
                    .catch { e ->
                        if (e is IOException) emit(emptyPreferences()) else throw e
                    }
                    .first()
            }
            applyPrefs(initialPrefs)
            initialized = true

            scope.launch {
                appCtx.guardDataStore.data
                    .catch { e ->
                        if (e is IOException) emit(emptyPreferences()) else throw e
                    }
                    .collect { prefs ->
                        applyPrefs(prefs)
                    }
            }
        }
    }

    private fun applyPrefs(prefs: Preferences) {
        val updated = GuardSettings(
            masterEnabled = prefs[KEY_MASTER_ENABLED] ?: true,
            pauseUntilEpochMs = prefs[KEY_PAUSE_UNTIL_MS] ?: 0L,
            visualShieldEnabled = prefs[KEY_VISUAL_SHIELD] ?: true,
            allowSingleDmMedia = prefs[KEY_ALLOW_SINGLE_DM_MEDIA] ?: false,
            impulseFrictionEnabled = prefs[KEY_IMPULSE_FRICTION] ?: false,
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
            blockedCount = prefs[KEY_BLOCKED_COUNT] ?: 0
        )
        currentSnapshot = updated
        _settingsFlow.value = updated
        _restrictedSettingsAckFlow.value = prefs[KEY_RESTRICTED_SETTINGS_ACK] ?: false
    }

    fun setMasterEnabled(context: Context, enabled: Boolean) {
        init(context)
        val next = currentSnapshot.copy(
            masterEnabled = enabled,
            pauseUntilEpochMs = if (enabled) 0L else currentSnapshot.pauseUntilEpochMs
        )
        applyImmediate(next)
        scope.launch {
            context.applicationContext.guardDataStore.edit { prefs ->
                prefs[KEY_MASTER_ENABLED] = enabled
                if (enabled) prefs[KEY_PAUSE_UNTIL_MS] = 0L
            }
        }
    }

    fun setPauseUntil(context: Context, pauseUntilEpochMs: Long) {
        init(context)
        val next = currentSnapshot.copy(pauseUntilEpochMs = pauseUntilEpochMs)
        applyImmediate(next)
        scope.launch {
            context.applicationContext.guardDataStore.edit { prefs ->
                prefs[KEY_PAUSE_UNTIL_MS] = pauseUntilEpochMs
            }
        }
    }

    fun setVisualShieldEnabled(context: Context, enabled: Boolean) {
        init(context)
        applyImmediate(currentSnapshot.copy(visualShieldEnabled = enabled))
        scope.launch {
            context.applicationContext.guardDataStore.edit { prefs ->
                prefs[KEY_VISUAL_SHIELD] = enabled
            }
        }
    }

    fun setAllowSingleDmMedia(context: Context, enabled: Boolean) {
        init(context)
        applyImmediate(currentSnapshot.copy(allowSingleDmMedia = enabled))
        scope.launch {
            context.applicationContext.guardDataStore.edit { prefs ->
                prefs[KEY_ALLOW_SINGLE_DM_MEDIA] = enabled
            }
        }
    }

    fun setImpulseFrictionEnabled(context: Context, enabled: Boolean) {
        init(context)
        applyImmediate(currentSnapshot.copy(impulseFrictionEnabled = enabled))
        scope.launch {
            context.applicationContext.guardDataStore.edit { prefs ->
                prefs[KEY_IMPULSE_FRICTION] = enabled
            }
        }
    }

    fun setOnboardingCompleted(context: Context, completed: Boolean) {
        init(context)
        applyImmediate(currentSnapshot.copy(onboardingCompleted = completed))
        scope.launch {
            context.applicationContext.guardDataStore.edit { prefs ->
                prefs[KEY_ONBOARDING_COMPLETED] = completed
            }
        }
    }

    fun setRestrictedSettingsAck(context: Context, acknowledged: Boolean) {
        init(context)
        _restrictedSettingsAckFlow.value = acknowledged
        scope.launch {
            context.applicationContext.guardDataStore.edit { prefs ->
                prefs[KEY_RESTRICTED_SETTINGS_ACK] = acknowledged
            }
        }
    }

    fun incrementBlockedCount(context: Context) {
        init(context)
        val updatedCount = currentSnapshot.blockedCount + 1
        applyImmediate(currentSnapshot.copy(blockedCount = updatedCount))
        scope.launch {
            context.applicationContext.guardDataStore.edit { prefs ->
                prefs[KEY_BLOCKED_COUNT] = (prefs[KEY_BLOCKED_COUNT] ?: 0) + 1
            }
        }
    }

    private fun applyImmediate(next: GuardSettings) {
        currentSnapshot = next
        _settingsFlow.value = next
    }
}
