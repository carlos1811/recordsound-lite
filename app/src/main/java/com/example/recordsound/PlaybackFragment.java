package com.example.recordsound;

import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.media.audiofx.Equalizer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

public class PlaybackFragment extends Fragment {

    private RecyclerView recyclerAudios;
    private SeekBar seekBar;
    private TextView txtCurrentTime;
    private TextView txtTotalTime;
    private TextView txtSelected;
    private Button btnPlay;
    private Button btnPause;
    private Button btnStop;
    private Button btnDelete;

    private ExoPlayer player;
    private Equalizer equalizer;
    private final ArrayList<File> audioFiles = new ArrayList<>();
    private AudioAdapter adapter;
    private int selectedPosition = -1;
    private boolean userSeeking = false;
    private String loadedFilePath;

    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable progressUpdater = new Runnable() {
        @Override
        public void run() {
            if (player != null && player.getPlaybackState() != Player.STATE_IDLE) {
                if (!userSeeking) {
                    int pos = (int) player.getCurrentPosition();
                    seekBar.setProgress(pos);
                    txtCurrentTime.setText(formatTime(pos));
                }
                handler.postDelayed(this, 300);
            }
        }
    };

    public PlaybackFragment() {
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_playback, container, false);
        recyclerAudios = root.findViewById(R.id.recyclerAudios);
        seekBar = root.findViewById(R.id.seekBar);
        txtCurrentTime = root.findViewById(R.id.txtCurrentTime);
        txtTotalTime = root.findViewById(R.id.txtTotalTime);
        txtSelected = root.findViewById(R.id.txtSelected);
        btnPlay = root.findViewById(R.id.btnPlay);
        btnPause = root.findViewById(R.id.btnPause);
        btnStop = root.findViewById(R.id.btnStop);
        btnDelete = root.findViewById(R.id.btnDelete);

        recyclerAudios.setLayoutManager(new LinearLayoutManager(getActivity()));
        adapter = new AudioAdapter();
        recyclerAudios.setAdapter(adapter);

        initPlayer();
        setupControls();
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadAudioFiles();
    }

    private void initPlayer() {
        if (getActivity() == null || player != null) return;
        player = new ExoPlayer.Builder(getActivity()).build();
        player.addListener(new Player.Listener() {
            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_READY) {
                    int duration = (int) Math.max(player.getDuration(), 0);
                    seekBar.setMax(duration);
                    txtTotalTime.setText("/ " + formatTime(duration));
                    applyEqualizer();
                    handler.post(progressUpdater);
                } else if (playbackState == Player.STATE_ENDED) {
                    seekBar.setProgress(seekBar.getMax());
                }
            }
        });
    }

    private void setupControls() {
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    if (player != null && loadedFilePath != null) {
                        player.seekTo(progress);
                    }
                    txtCurrentTime.setText(formatTime(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                userSeeking = false;
            }
        });

        btnPlay.setOnClickListener(v -> playSelected());
        btnPause.setOnClickListener(v -> {
            if (player != null && player.isPlaying()) {
                player.pause();
            }
        });
        btnStop.setOnClickListener(v -> stopPlayback());
        btnDelete.setOnClickListener(v -> deleteSelected());
    }

    private void loadAudioFiles() {
        if (getActivity() == null) return;
        File audioDir = new File(getActivity().getExternalFilesDir(Environment.DIRECTORY_MUSIC), "AudioRecordings");
        audioFiles.clear();

        if (audioDir.exists() && audioDir.isDirectory()) {
            File[] files = audioDir.listFiles((dir, name) ->
                    name.toLowerCase(Locale.getDefault()).endsWith(".m4a") ||
                            name.toLowerCase(Locale.getDefault()).endsWith(".3gp"));
            if (files != null) {
                Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
                String inProgressPath = RecordingSessionManager.isRecording()
                        ? RecordingSessionManager.getCurrentFilePath()
                        : null;
                for (File file : files) {
                    if (inProgressPath != null && inProgressPath.equals(file.getAbsolutePath())) {
                        continue;
                    }
                    audioFiles.add(file);
                }
            }
        }

        if (audioFiles.isEmpty()) {
            selectedPosition = -1;
            txtSelected.setText(getString(R.string.no_recordings));
        } else {
            if (selectedPosition < 0 || selectedPosition >= audioFiles.size()) {
                selectedPosition = 0;
            }
            txtSelected.setText(getString(R.string.selected_audio, audioFiles.get(selectedPosition).getName()));
        }
        adapter.notifyDataSetChanged();
    }

    private void playSelected() {
        if (selectedPosition < 0 || selectedPosition >= audioFiles.size()) {
            Toast.makeText(getActivity(), getString(R.string.no_recordings), Toast.LENGTH_SHORT).show();
            return;
        }
        File selected = audioFiles.get(selectedPosition);
        if (player == null) initPlayer();
        if (player == null) return;

        String selectedPath = selected.getAbsolutePath();
        boolean sameLoadedFile = selectedPath.equals(loadedFilePath);
        int targetPosition = sameLoadedFile ? seekBar.getProgress() : 0;

        if (!sameLoadedFile || player.getPlaybackState() == Player.STATE_IDLE) {
            MediaItem item = MediaItem.fromUri(Uri.fromFile(selected));
            player.setMediaItem(item);
            player.prepare();
            loadedFilePath = selectedPath;
        }

        if (player.getPlaybackState() == Player.STATE_ENDED && targetPosition >= seekBar.getMax()) {
            targetPosition = 0;
            seekBar.setProgress(0);
            txtCurrentTime.setText(formatTime(0));
        }

        if (targetPosition > 0) {
            player.seekTo(targetPosition);
        }

        player.play();
        txtSelected.setText(getString(R.string.selected_audio, selected.getName()));
        if (!sameLoadedFile) {
            Toast.makeText(getActivity(), getString(R.string.playing_audio, selected.getName()), Toast.LENGTH_SHORT).show();
        }
    }

    private void stopPlayback() {
        if (player != null) {
            player.pause();
            player.seekTo(0);
            seekBar.setProgress(0);
            txtCurrentTime.setText("00:00");
        }
        handler.removeCallbacks(progressUpdater);
    }

    private void applyEqualizer() {
        if (player == null || getContext() == null) {
            return;
        }

        int preset = RecordingSettings.getPlaybackEqPreset(requireContext());
        releaseEqualizer();
        if (preset == RecordingSettings.EQ_PRESET_FLAT) {
            return;
        }

        int audioSessionId = player.getAudioSessionId();
        if (audioSessionId <= 0) {
            return;
        }

        try {
            equalizer = new Equalizer(0, audioSessionId);
            equalizer.setEnabled(true);
            if (!applyMatchingDevicePreset(equalizer, preset)) {
                applyManualPreset(equalizer, preset);
            }
        } catch (RuntimeException ignored) {
            releaseEqualizer();
        }
    }

    private boolean applyMatchingDevicePreset(Equalizer eq, int targetPreset) {
        short presetsCount = eq.getNumberOfPresets();
        if (presetsCount <= 0) {
            return false;
        }
        for (short i = 0; i < presetsCount; i++) {
            String name = eq.getPresetName(i);
            if (name == null) {
                continue;
            }
            String normalized = name.toLowerCase(Locale.ROOT);
            if (targetPreset == RecordingSettings.EQ_PRESET_CLEAR_VOICE
                    && (normalized.contains("vocal")
                    || normalized.contains("voice")
                    || normalized.contains("treble"))) {
                eq.usePreset(i);
                return true;
            }
            if (targetPreset == RecordingSettings.EQ_PRESET_WARM_VOICE
                    && (normalized.contains("bass")
                    || normalized.contains("warm"))) {
                eq.usePreset(i);
                return true;
            }
        }
        return false;
    }

    private void applyManualPreset(Equalizer eq, int targetPreset) {
        short[] range = eq.getBandLevelRange();
        short minLevel = range[0];
        short maxLevel = range[1];
        short bands = eq.getNumberOfBands();
        for (short band = 0; band < bands; band++) {
            int centerHz = eq.getCenterFreq(band) / 1000;
            int level = 0;
            if (targetPreset == RecordingSettings.EQ_PRESET_CLEAR_VOICE) {
                if (centerHz >= 2000) level = 400;
                else if (centerHz >= 700) level = 250;
                else level = -120;
            } else if (targetPreset == RecordingSettings.EQ_PRESET_WARM_VOICE) {
                if (centerHz <= 250) level = 350;
                else if (centerHz <= 1000) level = 180;
                else level = -80;
            }
            short clampedLevel = (short) Math.max(minLevel, Math.min(maxLevel, level));
            eq.setBandLevel(band, clampedLevel);
        }
    }

    private void releaseEqualizer() {
        if (equalizer != null) {
            equalizer.release();
            equalizer = null;
        }
    }

    private void deleteSelected() {
        if (selectedPosition < 0 || selectedPosition >= audioFiles.size()) return;
        File selected = audioFiles.get(selectedPosition);
        boolean deletingCurrent = loadedFilePath != null
                && loadedFilePath.equals(selected.getAbsolutePath());
        if (deletingCurrent) {
            stopPlayback();
            if (player != null) {
                player.clearMediaItems();
            }
            loadedFilePath = null;
            txtTotalTime.setText("/ 00:00");
        }
        if (selected.delete()) {
            Toast.makeText(getActivity(), getString(R.string.deleted_audio), Toast.LENGTH_SHORT).show();
            loadAudioFiles();
        } else {
            Toast.makeText(getActivity(), getString(R.string.error_delete_audio), Toast.LENGTH_SHORT).show();
        }
    }

    private String formatTime(int millis) {
        int minutes = (millis / 1000) / 60;
        int seconds = (millis / 1000) % 60;
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
    }

    @Override
    public void onPause() {
        super.onPause();
        // No pausamos automáticamente al bloquear pantalla o salir temporalmente:
        // la reproducción solo debe detenerse al pulsar Stop.
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        handler.removeCallbacks(progressUpdater);
        releaseEqualizer();
        if (player != null) {
            player.release();
            player = null;
        }
    }

    private class AudioAdapter extends RecyclerView.Adapter<AudioAdapter.AudioViewHolder> {

        @NonNull
        @Override
        public AudioViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.list_item_audio, parent, false);
            return new AudioViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull AudioViewHolder holder, int position) {
            File file = audioFiles.get(position);
            holder.txtFileName.setText(file.getName());
            String date = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date(file.lastModified()));
            holder.txtFileMeta.setText(date);
            int bgColor = position == selectedPosition
                    ? ContextCompat.getColor(requireContext(), android.R.color.darker_gray)
                    : ContextCompat.getColor(requireContext(), android.R.color.transparent);
            holder.itemView.setBackgroundColor(bgColor);
            holder.itemView.setOnClickListener(v -> {
                selectedPosition = holder.getBindingAdapterPosition();
                notifyDataSetChanged();
                txtSelected.setText(getString(R.string.selected_audio, audioFiles.get(selectedPosition).getName()));
            });
        }

        @Override
        public int getItemCount() {
            return audioFiles.size();
        }

        class AudioViewHolder extends RecyclerView.ViewHolder {
            final TextView txtFileName;
            final TextView txtFileMeta;

            AudioViewHolder(@NonNull View itemView) {
                super(itemView);
                txtFileName = itemView.findViewById(R.id.txtFileName);
                txtFileMeta = itemView.findViewById(R.id.txtFileMeta);
            }
        }
    }
}
