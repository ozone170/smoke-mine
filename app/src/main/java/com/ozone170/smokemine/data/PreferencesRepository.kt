package com.ozone170.smokemine.data

import android.content.Context
import android.content.SharedPreferences

class PreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    var autoReconnect: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RECONNECT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RECONNECT, value).apply()

    var alarmSoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_ALARM_SOUND, true)
        set(value) = prefs.edit().putBoolean(KEY_ALARM_SOUND, value).apply()

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATION, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATION, value).apply()

    var swapLeftRight: Boolean
        get() = prefs.getBoolean(KEY_SWAP_LR, false)
        set(value) = prefs.edit().putBoolean(KEY_SWAP_LR, value).apply()

    var invertForwardBack: Boolean
        get() = prefs.getBoolean(KEY_INVERT_FB, false)
        set(value) = prefs.edit().putBoolean(KEY_INVERT_FB, value).apply()

    var collisionGuardEnabled: Boolean
        get() = prefs.getBoolean(KEY_COLLISION_GUARD, true)
        set(value) = prefs.edit().putBoolean(KEY_COLLISION_GUARD, value).apply()

    var stopDistanceCm: Int
        get() = prefs.getInt(KEY_STOP_CM, DEFAULT_STOP_CM)
        set(value) = prefs.edit().putInt(KEY_STOP_CM, value.coerceIn(15, 400)).apply()

    var warnDelta: Int
        get() = prefs.getInt(KEY_WARN_DELTA, DEFAULT_WARN_DELTA)
        set(value) = prefs.edit().putInt(KEY_WARN_DELTA, value.coerceIn(20, 584)).apply()

    var hazDelta: Int
        get() = prefs.getInt(KEY_HAZ_DELTA, DEFAULT_HAZ_DELTA)
        set(value) = prefs.edit().putInt(KEY_HAZ_DELTA, value.coerceIn(36, 600)).apply()

    var driveSpeed: Int
        get() = prefs.getInt(KEY_DRIVE_SPEED, DEFAULT_DRIVE_SPEED)
        set(value) = prefs.edit().putInt(KEY_DRIVE_SPEED, value.coerceIn(100, 255)).apply()

    var turnSpeed: Int
        get() = prefs.getInt(KEY_TURN_SPEED, DEFAULT_TURN_SPEED)
        set(value) = prefs.edit().putInt(KEY_TURN_SPEED, value.coerceIn(120, 255)).apply()

    var lastDeviceAddress: String?
        get() = prefs.getString(KEY_LAST_ADDR, null)
        set(value) = prefs.edit().putString(KEY_LAST_ADDR, value).apply()

    var lastDeviceName: String?
        get() = prefs.getString(KEY_LAST_NAME, null)
        set(value) = prefs.edit().putString(KEY_LAST_NAME, value).apply()

    companion object {
        private const val PREFS_NAME = "smokemine_v51_prefs"

        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect"
        private const val KEY_ALARM_SOUND = "alarm_sound"
        private const val KEY_VIBRATION = "vibration"
        private const val KEY_SWAP_LR = "swap_lr"
        private const val KEY_INVERT_FB = "invert_fb"
        private const val KEY_COLLISION_GUARD = "collision_guard"
        private const val KEY_STOP_CM = "stop_distance_cm"
        private const val KEY_WARN_DELTA = "warn_delta"
        private const val KEY_HAZ_DELTA = "haz_delta"
        private const val KEY_DRIVE_SPEED = "drive_speed"
        private const val KEY_TURN_SPEED = "turn_speed"
        private const val KEY_LAST_ADDR = "last_device_addr"
        private const val KEY_LAST_NAME = "last_device_name"

        const val DEFAULT_DRIVE_SPEED = 175
        const val DEFAULT_TURN_SPEED = 190
        const val DEFAULT_STOP_CM = 35
        const val DEFAULT_WARN_DELTA = 70
        const val DEFAULT_HAZ_DELTA = 140
    }
}
