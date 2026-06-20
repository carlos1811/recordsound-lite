package com.example.recordsound;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Environment;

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

    private RecordingSessionManager() {
    }

    public static synchronized void start(Context context, String format, int sampleRate) throws IOException {
        if (recording) return;

        File audioDir = new File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "AudioRecordings");
        if (!audioDir.exists()) {
            audioDir.mkdirs();
        }

        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        File audioFile = new File(audioDir, "audio_" + timeStamp + RecordingSettings.getExtension(format));
        currentFilePath = audioFile.getAbsolutePath();

        recorder = new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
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
        recordingStartMs = System.currentTimeMillis();
        recording = true;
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
            if (recorder != null) {
                recorder.release();
                recorder = null;
            }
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
}
