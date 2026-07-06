package com.example.recordsound;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public class SettingsFragment extends Fragment {

    private Spinner spinnerSampleRate;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_settings, container, false);

        spinnerSampleRate = root.findViewById(R.id.spinnerSampleRate);
        Button btnSave = root.findViewById(R.id.btnSaveSettings);

        String[] sampleRates = new String[]{"16000", "22050", "44100", "48000"};
        ArrayAdapter<String> sampleAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                sampleRates
        );
        sampleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerSampleRate.setAdapter(sampleAdapter);

        loadCurrentValues(sampleRates);

        btnSave.setOnClickListener(v -> {
            int selectedSampleRate = Integer.parseInt(String.valueOf(spinnerSampleRate.getSelectedItem()));

            RecordingSettings.setSampleRate(requireContext(), selectedSampleRate);
            Toast.makeText(requireContext(), getString(R.string.settings_saved), Toast.LENGTH_SHORT).show();
        });

        return root;
    }

    private void loadCurrentValues(String[] sampleRates) {
        int savedSampleRate = RecordingSettings.getSampleRate(requireContext());

        int rateIndex = 0;
        for (int i = 0; i < sampleRates.length; i++) {
            if (Integer.parseInt(sampleRates[i]) == savedSampleRate) {
                rateIndex = i;
                break;
            }
        }
        spinnerSampleRate.setSelection(rateIndex);
    }
}
