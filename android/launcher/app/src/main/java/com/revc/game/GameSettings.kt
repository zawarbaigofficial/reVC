package com.revc.game

import android.content.Context
import kotlin.math.max

/**
 * Phone settings shared by the start screen and the game activity.
 *
 * The graphics mode sets the internal render resolution: the game is drawn
 * smaller and Android scales it back to the screen. The touch pad stays at
 * full resolution.
 */
object GameSettings {
    const val PROFILE_PERFORMANCE = 0
    const val PROFILE_BALANCED = 1
    const val PROFILE_ULTRA = 2
    const val PROFILE_COUNT = 3

    private const val PREFS = "revc_mobile_settings"
    private const val KEY_PROFILE = "quality_profile"
    private const val KEY_FPS = "fps_cap"
    private const val KEY_DYNRES = "dynamic_resolution"
    private const val KEY_FPS_OVERLAY = "fps_overlay"
    private const val KEY_SETTINGS_VERSION = "settings_version"
    private const val CURRENT_SETTINGS_VERSION = 1

    private val RENDER_SCALE = intArrayOf(55, 85, 100)
    private val LOD_SCALE = floatArrayOf(0.50f, 0.85f, 1.15f)
    private val DENSITY_SCALE = floatArrayOf(0.50f, 0.80f, 1.00f)

    private val PROFILE_NAMES = arrayOf("PERFORMANCE", "BALANCED", "ULTRA")

    private val PROFILE_DESCRIPTIONS = arrayOf(
        "Best speed while driving. Draws the game at 55% of screen resolution. Traffic density 50%.",
        "Good speed with a sharper picture. Draws the game at 85% of screen resolution. Traffic density 80%.",
        "Full phone resolution. Best on fast phones. Traffic density 100%."
    )

    // Scale really applied by GameActivity to the game surface (0.35..1.00).
    // TouchControlsView uses it to map menu taps to the smaller game picture.
    @Volatile
    private var activeRenderScale = 1.0f

    @JvmStatic
    fun migrateIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getInt(KEY_SETTINGS_VERSION, 0) < CURRENT_SETTINGS_VERSION) {
            prefs.edit()
                .putInt(KEY_PROFILE, PROFILE_PERFORMANCE)
                .putInt(KEY_FPS, 30)
                .putBoolean(KEY_DYNRES, true)
                .putInt(KEY_SETTINGS_VERSION, CURRENT_SETTINGS_VERSION)
                .apply()
        }
    }

    @JvmStatic
    fun getProfile(context: Context): Int {
        migrateIfNeeded(context)
        val profile = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_PROFILE, PROFILE_PERFORMANCE)
        return clampProfile(profile)
    }

    @JvmStatic
    fun setProfile(context: Context, profile: Int) {
        val clamped = clampProfile(profile)
        // Selecting a profile also resets the frame cap to that profile's
        // default, so tapping PERFORMANCE really gives 30 fps even if 60
        // was picked before. The 30/60 chips can still override afterwards.
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_PROFILE, clamped)
            .putInt(KEY_FPS, if (clamped == PROFILE_PERFORMANCE) 30 else 60)
            .putInt(KEY_SETTINGS_VERSION, CURRENT_SETTINGS_VERSION)
            .apply()
    }

    @JvmStatic
    fun getRenderScalePercent(context: Context): Int = RENDER_SCALE[getProfile(context)]

    /** Detail draw distance scale passed to the engine as --lod. */
    @JvmStatic
    fun getLodScale(context: Context): Float = LOD_SCALE[getProfile(context)]

    /** Traffic density scale corresponding to the quality profile. */
    @JvmStatic
    fun getDensityScale(context: Context): Float = DENSITY_SCALE[getProfile(context)]

    @JvmStatic
    fun getFpsCap(context: Context): Int {
        val fps = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_FPS, -1)
        if (fps == 30 || fps == 60) return fps
        return if (getProfile(context) == PROFILE_PERFORMANCE) 30 else 60
    }

    @JvmStatic
    fun setFpsCap(context: Context, fps: Int) {
        val value = if (fps <= 30) 30 else 60
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_FPS, value)
            .putInt(KEY_SETTINGS_VERSION, CURRENT_SETTINGS_VERSION)
            .apply()
    }

    @JvmStatic
    fun isDynamicResolutionEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_DYNRES, true)
    }

    @JvmStatic
    fun setDynamicResolutionEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DYNRES, enabled).apply()
    }

    @JvmStatic
    fun getDynamicResolutionMaxPercent(context: Context): Int = getRenderScalePercent(context)

    @JvmStatic
    fun getDynamicResolutionMinPercent(context: Context): Int = max(35, getDynamicResolutionMaxPercent(context) - 30)

    @JvmStatic
    fun getFpsOverlay(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_FPS_OVERLAY, false)
    }

    @JvmStatic
    fun setFpsOverlay(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_FPS_OVERLAY, enabled).apply()
    }

    @JvmStatic
    fun getProfileName(profile: Int): String = PROFILE_NAMES[clampProfile(profile)]

    @JvmStatic
    fun getProfileDescription(profile: Int): String = PROFILE_DESCRIPTIONS[clampProfile(profile)]

    @JvmStatic
    fun getActiveRenderScale(): Float = activeRenderScale

    @JvmStatic
    fun setActiveRenderScale(scale: Float) {
        activeRenderScale = if (scale in 0.35f..1.0f) scale else 1.0f
    }

    private fun clampProfile(profile: Int): Int = profile.coerceIn(PROFILE_PERFORMANCE, PROFILE_COUNT - 1)
}
