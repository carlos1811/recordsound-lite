package com.example.recordsound;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Environment;
import android.os.PowerManager;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class RecordingSessionManager {

    private static MediaRecorder recorder;
    private static boolean recording = false;
    private static String currentFilePath;
    private static long recordingStartMs;
    private static PowerManager.WakeLock wakeLock;

    private RecordingSessionManager() {
    }

    public static synchronized void start(Context context, String format, int sampleRate, boolean noiseReductionEnabled) throws IOException {
        if (recording) return;

        File audioDir = new File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "AudioRecordings");
        if (!audioDir.exists()) {
            audioDir.mkdirs();
        }

        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        File audioFile = new File(audioDir, "audio_" + timeStamp + RecordingSettings.getExtension(format));
        currentFilePath = audioFile.getAbsolutePath();

        acquireWakeLock(context);
        try {
            int preferredAudioSource = noiseReductionEnabled
                    ? MediaRecorder.AudioSource.VOICE_RECOGNITION
                    : MediaRecorder.AudioSource.MIC;
            try {
                startRecorderWithSource(format, sampleRate, preferredAudioSource);
            } catch (IOException | RuntimeException firstError) {
                if (preferredAudioSource == MediaRecorder.AudioSource.MIC) {
                    throw firstError;
                }
                releaseRecorder();
                startRecorderWithSource(format, sampleRate, MediaRecorder.AudioSource.MIC);
            }
            recordingStartMs = System.currentTimeMillis();
            recording = true;
        } catch (IOException | RuntimeException e) {
            releaseRecorder();
            releaseWakeLock();
            currentFilePath = null;
            throw e;
        }
    }

    private static void startRecorderWithSource(String format, int sampleRate, int audioSource) throws IOException {
        recorder = new MediaRecorder();
        recorder.setAudioSource(audioSource);
        recorder.setOutputFile(currentFilePath);

        if (RecordingSettings.FORMAT_3GP.equals(format)) {
            recorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
        } else {
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioEncodingBitRate(128000);
            recorder.setAudioSamplingRate(sampleRate);
        }
        recorder.prepare();
        recorder.start();
    }

    public static synchronized void stop() {
        if (!recording) return;
        try {
            if (recorder != null) {
                recorder.stop();
            }
        } catch (RuntimeException ignored) {
            // Puede ocurrir si la grabación es demasiado corta
        } finally {
            releaseRecorder();
            releaseWakeLock();
            recording = false;
        }
    }

    public static synchronized boolean isRecording() {
        return recording;
    }

    public static synchronized String getCurrentFilePath() {
        return currentFilePath;
    }

    public static synchronized long getRecordingStartMs() {
        return recordingStartMs;
    }

    public static synchronized long getCurrentFileSizeBytes() {
        if (currentFilePath == null) return 0L;
        File file = new File(currentFilePath);
        return file.exists() ? file.length() : 0L;
    }

    private static void releaseRecorder() {
        if (recorder != null) {
            recorder.release();
            recorder = null;
        }
    }

    private static void acquireWakeLock(Context context) {
        if (wakeLock != null && wakeLock.isHeld()) {
            return;
        }
        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (powerManager == null) {
            return;
        }
        wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "RecordSound:RecordingWakeLock"
        );
        wakeLock.setReferenceCounted(false);
        wakeLock.acquire();
    }

    private static void releaseWakeLock() {
        if (wakeLock != null) {
            if (wakeLock.isHeld()) {
                wakeLock.release();
            }
            wakeLock = null;
        }
    }
}
