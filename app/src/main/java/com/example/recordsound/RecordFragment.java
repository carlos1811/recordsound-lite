package com.example.recordsound;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.Locale;

public class RecordFragment extends Fragment {

    private Button btnRecord;
    private TextView txtStatus;
    private TextView txtTimer;
    private TextView txtSize;

    private final android.os.Handler timerHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!RecordingSessionManager.isRecording()) return;
            long elapsed = System.currentTimeMillis() - RecordingSessionManager.getRecordingStartMs();
            int totalSeconds = (int) (elapsed / 1000);
            int minutes = totalSeconds / 60;
            int seconds = totalSeconds % 60;
            txtTimer.setText(getString(R.string.record_time, String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)));
            long bytes = RecordingSessionManager.getCurrentFileSizeBytes();
            txtSize.setText(getString(R.string.record_size, formatBytes(bytes)));
            timerHandler.postDelayed(this, 500);
        }
    };

    private final ActivityResultLauncher<String> recordPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startRecording();
                } else {
                    txtStatus.setText(getString(R.string.status_permission_denied));
                    Toast.makeText(getActivity(), getString(R.string.status_permission_denied), Toast.LENGTH_LONG).show();
                }
            });

    public RecordFragment() {
        // Constructor vacio requerido
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View rootView = inflater.inflate(R.layout.fragment_record, container, false);
        btnRecord = rootView.findViewById(R.id.btnRecord);
        txtStatus = rootView.findViewById(R.id.txtStatus);
        txtTimer = rootView.findViewById(R.id.txtTimer);
        txtSize = rootView.findViewById(R.id.txtSize);
        if (RecordingSessionManager.isRecording()) {
            btnRecord.setText(getString(R.string.stop_recording));
            txtStatus.setText(getString(R.string.status_recording));
            timerHandler.removeCallbacks(timerRunnable);
            timerHandler.post(timerRunnable);
        } else {
            txtStatus.setText(getString(R.string.status_idle));
            txtTimer.setText(getString(R.string.record_time_default));
            txtSize.setText(getString(R.string.record_size_default));
            btnRecord.setText(getString(R.string.start_recording));
        }

        btnRecord.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (RecordingSessionManager.isRecording()) {
                    stopRecording();
                    return;
                }
                if (checkPermissions()) {
                    startRecording();
                } else {
                    recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
                }
            }
        });

        return rootView;
    }

    private boolean checkPermissions() {
        return ContextCompat.checkSelfPermission(getActivity(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        // Se maneja con ActivityResultLauncher, se deja por compatibilidad.
    }

    private void startRecording() {
        String selectedFormat = RecordingSettings.getFormat(requireContext());
        int selectedSampleRate = RecordingSettings.getSampleRate(requireContext());
        try {
            RecordingSessionManager.start(requireContext(), selectedFormat, selectedSampleRate);
            btnRecord.setText(getString(R.string.stop_recording));
            txtStatus.setText(getString(R.string.status_recording));
            txtSize.setText(getString(R.string.record_size, formatBytes(0)));
            timerHandler.post(timerRunnable);
        } catch (IOException e) {
            e.printStackTrace();
            txtStatus.setText(getString(R.string.status_idle));
            Toast.makeText(getActivity(), "Error al iniciar la grabacion", Toast.LENGTH_SHORT).show();
        }
    }

    private void stopRecording() {
        timerHandler.removeCallbacks(timerRunnable);
        RecordingSessionManager.stop();
        btnRecord.setText(getString(R.string.start_recording));
        txtTimer.setText(getString(R.string.record_time_default));
        txtSize.setText(getString(R.string.record_size_default));
        String currentPath = RecordingSessionManager.getCurrentFilePath();
        if (currentPath != null) {
            txtStatus.setText(getString(R.string.status_saved, currentPath));
        } else {
            txtStatus.setText(getString(R.string.status_idle));
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        // La grabación se mantiene activa aunque cambies de pestaña.
        timerHandler.removeCallbacks(timerRunnable);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (RecordingSessionManager.isRecording()) {
            btnRecord.setText(getString(R.string.stop_recording));
            txtStatus.setText(getString(R.string.status_recording));
            timerHandler.removeCallbacks(timerRunnable);
            timerHandler.post(timerRunnable);
        }
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format(Locale.getDefault(), "%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        return String.format(Locale.getDefault(), "%.2f MB", mb);
    }
}
