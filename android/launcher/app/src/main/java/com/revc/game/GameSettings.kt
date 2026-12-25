package com.revc.game

import android.content.Context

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

    private val RENDER_SCALE = intArrayOf(70, 85, 100)
    private val LOD_SCALE = floatArrayOf(0.65f, 0.85f, 1.15f)

    private val PROFILE_NAMES = arrayOf("PERFORMANCE", "BALANCED", "ULTRA")

    private val PROFILE_DESCRIPTIONS = arrayOf(
        "Best speed while driving. Draws the game at 70% of screen resolution.",
        "Good speed with a sharper picture. Draws the game at 85% of screen resolution.",
        "Full phone resolution. Best on fast phones."
    )

    // Scale really applied by GameActivity to the game surface (0.70..1.00).
    // TouchControlsView uses it to map menu taps to the smaller game picture.
    @Volatile
    private var activeRenderScale = 1.0f

    @JvmStatic
    fun getProfile(context: Context): Int {
        val profile = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_PROFILE, PROFILE_PERFORMANCE)
        return clampProfile(profile)
    }

    @JvmStatic
    fun setProfile(context: Context, profile: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_PROFILE, clampProfile(profile)).apply()
    }

    @JvmStatic
    fun getRenderScalePercent(context: Context): Int = RENDER_SCALE[getProfile(context)]

    /** Detail draw distance scale passed to the engine as --lod. */
    @JvmStatic
    fun getLodScale(context: Context): Float = LOD_SCALE[getProfile(context)]

    @JvmStatic
    fun getProfileName(profile: Int): String = PROFILE_NAMES[clampProfile(profile)]

    @JvmStatic
    fun getProfileDescription(profile: Int): String = PROFILE_DESCRIPTIONS[clampProfile(profile)]

    @JvmStatic
    fun getActiveRenderScale(): Float = activeRenderScale

    @JvmStatic
    fun setActiveRenderScale(scale: Float) {
        activeRenderScale = if (scale in 0.4f..1.0f) scale else 1.0f
    }

    private fun clampProfile(profile: Int): Int = profile.coerceIn(PROFILE_PERFORMANCE, PROFILE_COUNT - 1)
}
