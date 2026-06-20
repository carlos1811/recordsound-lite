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

    private Spinner spinnerFormat;
    private Spinner spinnerSampleRate;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_settings, container, false);

        spinnerFormat = root.findViewById(R.id.spinnerFormat);
        spinnerSampleRate = root.findViewById(R.id.spinnerSampleRate);
        Button btnSave = root.findViewById(R.id.btnSaveSettings);

        String[] formats = new String[]{"M4A (AAC)", "3GP (AMR)"};
        ArrayAdapter<String> formatAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                formats
        );
        formatAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFormat.setAdapter(formatAdapter);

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
            String selectedFormat = spinnerFormat.getSelectedItemPosition() == 1
                    ? RecordingSettings.FORMAT_3GP
                    : RecordingSettings.FORMAT_M4A;
            int selectedSampleRate = Integer.parseInt(String.valueOf(spinnerSampleRate.getSelectedItem()));

            RecordingSettings.setFormat(requireContext(), selectedFormat);
            RecordingSettings.setSampleRate(requireContext(), selectedSampleRate);
            Toast.makeText(requireContext(), getString(R.string.settings_saved), Toast.LENGTH_SHORT).show();
        });

        return root;
    }

    private void loadCurrentValues(String[] sampleRates) {
        String savedFormat = RecordingSettings.getFormat(requireContext());
        int savedSampleRate = RecordingSettings.getSampleRate(requireContext());

        spinnerFormat.setSelection(RecordingSettings.FORMAT_3GP.equals(savedFormat) ? 1 : 0);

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
