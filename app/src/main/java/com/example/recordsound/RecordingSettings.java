package com.example.recordsound;

import android.content.Context;
import android.content.SharedPreferences;

public final class RecordingSettings {

    public static final String FORMAT_M4A = "m4a";
    public static final String FORMAT_3GP = "3gp";

    public static final int DEFAULT_SAMPLE_RATE = 44100;
    public static final boolean DEFAULT_NOISE_REDUCTION = true;

    public static final int EQ_PRESET_FLAT = 0;
    public static final int EQ_PRESET_CLEAR_VOICE = 1;
    public static final int EQ_PRESET_WARM_VOICE = 2;

    private static final String PREFS_NAME = "recording_settings";
    private static final String KEY_FORMAT = "format";
    private static final String KEY_SAMPLE_RATE = "sample_rate";
    private static final String KEY_NOISE_REDUCTION = "noise_reduction";
    private static final String KEY_PLAYBACK_EQ_PRESET = "playback_eq_preset";

    private RecordingSettings() {
    }

    public static String getFormat(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_FORMAT, FORMAT_M4A);
    }

    public static int getSampleRate(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_SAMPLE_RATE, DEFAULT_SAMPLE_RATE);
    }

    public static boolean isNoiseReductionEnabled(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_NOISE_REDUCTION, DEFAULT_NOISE_REDUCTION);
    }

    public static int getPlaybackEqPreset(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_PLAYBACK_EQ_PRESET, EQ_PRESET_FLAT);
    }

    public static void setFormat(Context context, String format) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_FORMAT, format)
                .apply();
    }

    public static void setSampleRate(Context context, int sampleRate) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_SAMPLE_RATE, sampleRate)
                .apply();
    }

    public static void setNoiseReductionEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_NOISE_REDUCTION, enabled)
                .apply();
    }

    public static void setPlaybackEqPreset(Context context, int preset) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_PLAYBACK_EQ_PRESET, preset)
                .apply();
    }

    public static String getExtension(String format) {
        if (FORMAT_3GP.equals(format)) {
            return ".3gp";
        }
        return ".m4a";
    }
}
