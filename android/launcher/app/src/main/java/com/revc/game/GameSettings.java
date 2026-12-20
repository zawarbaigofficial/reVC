package com.revc.game;

import android.content.Context;

/**
 * Phone settings shared by the start screen and the game activity.
 *
 * The graphics mode sets the internal render resolution (the game is drawn
 * smaller and Android scales it back to the screen) and the world draw
 * distance. Both make driving much faster on phones.
 */
public final class GameSettings {

    public static final int PROFILE_PERFORMANCE = 0;
    public static final int PROFILE_BALANCED = 1;
    public static final int PROFILE_ULTRA = 2;
    public static final int PROFILE_COUNT = 3;

    private static final String PREFS = "revc_mobile_settings";
    private static final String KEY_PROFILE = "quality_profile";

    // Internal render resolution, in percent of the screen size.
    private static final int[] RENDER_SCALE = { 70, 85, 100 };

    // Multiplier for the world draw distance (1.20 is the PC default).
    private static final float[] LOD_SCALE = { 0.65f, 0.85f, 1.15f };

    private static final String[] PROFILE_NAMES = {
            "PERFORMANCE", "BALANCED", "ULTRA"
    };

    private static final String[] PROFILE_DESCRIPTIONS = {
            "Best speed while driving. Draws at 70% and uses a shorter view distance.",
            "Good speed with a sharper picture. Draws at 85% with a medium view distance.",
            "Full phone resolution and the longest view distance. Needs a fast phone."
    };

    // Scale really applied by GameActivity to the game surface (0.70..1.00).
    // TouchControlsView uses it to map menu taps to the smaller game picture.
    private static volatile float activeRenderScale = 1.0f;

    private GameSettings() {
    }

    public static int getProfile(Context context) {
        int profile = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_PROFILE, PROFILE_PERFORMANCE);
        return Math.max(PROFILE_PERFORMANCE, Math.min(PROFILE_COUNT - 1, profile));
    }

    public static void setProfile(Context context, int profile) {
        profile = Math.max(PROFILE_PERFORMANCE, Math.min(PROFILE_COUNT - 1, profile));
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putInt(KEY_PROFILE, profile).apply();
    }

    public static int getRenderScalePercent(Context context) {
        return RENDER_SCALE[getProfile(context)];
    }

    public static float getLodScale(Context context) {
        return LOD_SCALE[getProfile(context)];
    }

    public static String getProfileName(int profile) {
        return PROFILE_NAMES[clampProfile(profile)];
    }

    public static String getProfileDescription(int profile) {
        return PROFILE_DESCRIPTIONS[clampProfile(profile)];
    }

    public static float getActiveRenderScale() {
        return activeRenderScale;
    }

    public static void setActiveRenderScale(float scale) {
        activeRenderScale = (scale >= 0.4f && scale <= 1.0f) ? scale : 1.0f;
    }

    private static int clampProfile(int profile) {
        return Math.max(PROFILE_PERFORMANCE, Math.min(PROFILE_COUNT - 1, profile));
    }
}
