package com.example.recordsound;

import android.content.Context;
import android.content.SharedPreferences;

public final class RecordingSettings {

    public static final String FORMAT_M4A = "m4a";

    public static final int DEFAULT_SAMPLE_RATE = 44100;

    private static final String PREFS_NAME = "recording_settings";
    private static final String KEY_SAMPLE_RATE = "sample_rate";

    private RecordingSettings() {
    }

    public static int getSampleRate(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_SAMPLE_RATE, DEFAULT_SAMPLE_RATE);
    }

    public static void setSampleRate(Context context, int sampleRate) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_SAMPLE_RATE, sampleRate)
                .apply();
    }

    public static String getExtension(String format) {
        return ".m4a";
    }
}
