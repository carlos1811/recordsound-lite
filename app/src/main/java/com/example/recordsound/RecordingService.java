package com.example.recordsound;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;

public class RecordingService extends Service {

    public static final String ACTION_START = "com.example.recordsound.action.START_RECORDING";
    public static final String ACTION_STOP = "com.example.recordsound.action.STOP_RECORDING";
    private static final String EXTRA_FORMAT = "extra_format";
    private static final String EXTRA_SAMPLE_RATE = "extra_sample_rate";
    private static final String EXTRA_NOISE_REDUCTION = "extra_noise_reduction";
    private static final String CHANNEL_ID = "recording_channel";
    private static final int NOTIFICATION_ID = 1001;

    public static void startRecording(Context context, String format, int sampleRate, boolean noiseReductionEnabled) {
        Intent intent = new Intent(context, RecordingService.class);
        intent.setAction(ACTION_START);
        intent.putExtra(EXTRA_FORMAT, format);
        intent.putExtra(EXTRA_SAMPLE_RATE, sampleRate);
        intent.putExtra(EXTRA_NOISE_REDUCTION, noiseReductionEnabled);
        ContextCompat.startForegroundService(context, intent);
    }

    public static void stopRecording(Context context) {
        Intent intent = new Intent(context, RecordingService.class);
        intent.setAction(ACTION_STOP);
        context.startService(intent);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null) {
            if (RecordingSessionManager.isRecording()) {
                startForegroundInternal(buildNotification(getString(R.string.status_recording)));
            } else {
                stopSelf();
            }
            return START_STICKY;
        }

        String action = intent.getAction();
        if (ACTION_START.equals(action)) {
            handleStart(intent);
        } else if (ACTION_STOP.equals(action)) {
            handleStop();
        }
        return START_STICKY;
    }

    private void handleStart(Intent intent) {
        if (RecordingSessionManager.isRecording()) {
            startForegroundInternal(buildNotification(getString(R.string.status_recording)));
            return;
        }

        startForegroundInternal(buildNotification(getString(R.string.notification_recording_starting)));

        String format = intent.getStringExtra(EXTRA_FORMAT);
        if (format == null) {
            format = RecordingSettings.FORMAT_M4A;
        }
        int sampleRate = intent.getIntExtra(EXTRA_SAMPLE_RATE, 44100);
        boolean noiseReductionEnabled = intent.getBooleanExtra(EXTRA_NOISE_REDUCTION, true);

        try {
            RecordingSessionManager.start(getApplicationContext(), format, sampleRate, noiseReductionEnabled);
            Notification recordingNotification = buildNotification(getString(R.string.status_recording));
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.notify(NOTIFICATION_ID, recordingNotification);
            }
        } catch (IOException | RuntimeException e) {
            RecordingSessionManager.stop();
            Toast.makeText(getApplicationContext(), getString(R.string.error_start_recording), Toast.LENGTH_SHORT).show();
            stopForeground(true);
            stopSelf();
        }
    }

    private void handleStop() {
        RecordingSessionManager.stop();
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (RecordingSessionManager.isRecording()) {
            RecordingSessionManager.stop();
        }
    }

    private void startForegroundInternal(Notification notification) {
        createNotificationChannel();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private Notification buildNotification(String contentText) {
        Intent openAppIntent = new Intent(this, MainActivity.class);
        openAppIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openAppPendingIntent = PendingIntent.getActivity(
                this,
                0,
                openAppIntent,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                        : PendingIntent.FLAG_UPDATE_CURRENT
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle(getString(R.string.notification_recording_title))
                .setContentText(contentText)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setContentIntent(openAppPendingIntent)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null || manager.getNotificationChannel(CHANNEL_ID) != null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_recording_channel_name),
                NotificationManager.IMPORTANCE_LOW
        );
        channel.setDescription(getString(R.string.notification_recording_channel_description));
        manager.createNotificationChannel(channel);
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
