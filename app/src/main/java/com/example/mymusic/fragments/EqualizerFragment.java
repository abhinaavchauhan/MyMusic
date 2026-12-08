package com.example.mymusic.fragments;

import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mymusic.audio.AudioEffectsManager;
import com.example.mymusic.audio.AudioEngineBridge;
import com.example.mymusic.databinding.FragmentEqualizerBinding;
import com.google.android.material.chip.Chip;

import java.util.Locale;

/**
 * Equalizer screen connected directly to ExoPlayer's active audio session via AudioEffectsManager.
 */
public class EqualizerFragment extends Fragment {

    private FragmentEqualizerBinding binding;
    private AudioEffectsManager effectsManager;
    private boolean isPopulating = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEqualizerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnEqBack.setOnClickListener(v -> getParentFragmentManager().popBackStack());
        effectsManager = AudioEngineBridge.getInstance().getAudioEffectsManager();

        if (effectsManager == null || !effectsManager.isEqualizerSupported()) {
            renderUnsupportedOrDisconnected();
            return;
        }

        renderEqualizerControls();
    }

    private void renderUnsupportedOrDisconnected() {
        binding.switchEqEnabled.setEnabled(false);
        binding.btnEqReset.setEnabled(false);
        binding.txtPresetsLabel.setVisibility(View.GONE);
        binding.cardEqBands.setVisibility(View.GONE);
        binding.cardEqEnhancements.setVisibility(View.GONE);
        binding.txtEqStatus.setText(effectsManager == null
                ? "Start playing a track to initialize the audio session."
                : "Hardware audio equalizer is not supported on this device.");
    }

    private void renderEqualizerControls() {
        isPopulating = true;
        binding.switchEqEnabled.setEnabled(true);
        binding.switchEqEnabled.setChecked(effectsManager.isEnabled());
        binding.txtEqStatus.setText(effectsManager.isEnabled()
                ? "Active · Real-time audio processing enabled"
                : "Bypassed · Toggle switch to enable");

        binding.switchEqEnabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isPopulating) return;
            effectsManager.setEnabled(isChecked);
            binding.txtEqStatus.setText(isChecked
                    ? "Active · Real-time audio processing enabled"
                    : "Bypassed · Toggle switch to enable");
            updateControlsEnabledState(isChecked);
        });

        binding.btnEqReset.setOnClickListener(v -> {
            effectsManager.resetToFlat();
            renderEqualizerControls();
            Toast.makeText(requireContext(), "Equalizer reset to flat", Toast.LENGTH_SHORT).show();
        });

        populatePresets();
        populateBands();
        populateEnhancements();
        updateControlsEnabledState(effectsManager.isEnabled());
        isPopulating = false;
    }

    private void populatePresets() {
        binding.chipGroupEqPresets.removeAllViews();
        String[] presets = effectsManager.getPresetNames();
        int selected = effectsManager.getSelectedPreset();

        if (presets.length == 0) {
            binding.txtPresetsLabel.setVisibility(View.GONE);
            return;
        }
        binding.txtPresetsLabel.setVisibility(View.VISIBLE);
        for (int i = 0; i < presets.length; i++) {
            final short idx = (short) i;
            Chip chip = new Chip(requireContext());
            chip.setText(presets[i]);
            chip.setCheckable(true);
            chip.setChecked(i == selected);
            chip.setOnClickListener(v -> {
                effectsManager.usePreset(idx);
                populateBands();
                updateControlsEnabledState(effectsManager.isEnabled());
            });
            binding.chipGroupEqPresets.addView(chip);
        }
    }

    private void populateBands() {
        binding.eqBandsContainer.removeAllViews();
        int bandCount = effectsManager.getNumberOfBands();
        short[] range = effectsManager.getBandLevelRange();
        final short minLevel = range[0];
        final short maxLevel = range[1];
        int totalSpan = Math.max(1, maxLevel - minLevel);

        TypedValue tvOnSurface = new TypedValue();
        TypedValue tvPrimary = new TypedValue();
        requireContext().getTheme().resolveAttribute(com.google.android.material.R.attr.colorOnSurface, tvOnSurface, true);
        requireContext().getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tvPrimary, true);

        for (short band = 0; band < bandCount; band++) {
            final short bandIndex = band;
            int freqHz = effectsManager.getCenterFreqHz(band);
            String freqLabel = freqHz >= 1000
                    ? String.format(Locale.US, "%.1f kHz", freqHz / 1000.0)
                    : freqHz + " Hz";
            short currentLevel = effectsManager.getBandLevel(band);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, 8, 0, 12);

            LinearLayout labelRow = new LinearLayout(requireContext());
            labelRow.setOrientation(LinearLayout.HORIZONTAL);

            TextView txtFreq = new TextView(requireContext());
            txtFreq.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            txtFreq.setText(freqLabel);
            txtFreq.setTextColor(tvOnSurface.data);
            txtFreq.setTextSize(14f);

            TextView txtDb = new TextView(requireContext());
            txtDb.setText(formatDb(currentLevel));
            txtDb.setTextColor(tvPrimary.data);
            txtDb.setTextSize(13f);

            labelRow.addView(txtFreq);
            labelRow.addView(txtDb);

            SeekBar seekBar = new SeekBar(requireContext());
            seekBar.setMax(totalSpan);
            seekBar.setProgress(Math.max(0, Math.min(totalSpan, currentLevel - minLevel)));
            seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    short level = (short) (minLevel + progress);
                    txtDb.setText(formatDb(level));
                    effectsManager.setBandLevel(bandIndex, level);
                    binding.chipGroupEqPresets.clearCheck();
                }

                @Override
                public void onStartTrackingTouch(SeekBar sb) {}

                @Override
                public void onStopTrackingTouch(SeekBar sb) {}
            });

            row.addView(labelRow);
            row.addView(seekBar);
            binding.eqBandsContainer.addView(row);
        }
    }

    private void populateEnhancements() {
        boolean bassSupported = effectsManager.isBassBoostSupported();
        boolean virtSupported = effectsManager.isVirtualizerSupported();
        binding.bassBoostSection.setVisibility(bassSupported ? View.VISIBLE : View.GONE);
        binding.virtualizerSection.setVisibility(virtSupported ? View.VISIBLE : View.GONE);
        binding.cardEqEnhancements.setVisibility((bassSupported || virtSupported) ? View.VISIBLE : View.GONE);

        if (bassSupported) {
            short bass = effectsManager.getBassBoostStrength();
            binding.seekbarBassBoost.setProgress(bass);
            binding.txtBassValue.setText((bass / 10) + "%");
            binding.seekbarBassBoost.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    binding.txtBassValue.setText((progress / 10) + "%");
                    effectsManager.setBassBoostStrength((short) progress);
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }

        if (virtSupported) {
            short virt = effectsManager.getVirtualizerStrength();
            binding.seekbarVirtualizer.setProgress(virt);
            binding.txtVirtualizerValue.setText((virt / 10) + "%");
            binding.seekbarVirtualizer.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    binding.txtVirtualizerValue.setText((progress / 10) + "%");
                    effectsManager.setVirtualizerStrength((short) progress);
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
    }

    private void updateControlsEnabledState(boolean enabled) {
        float alpha = enabled ? 1.0f : 0.45f;
        binding.cardEqBands.setAlpha(alpha);
        binding.cardEqEnhancements.setAlpha(alpha);
        binding.chipGroupEqPresets.setAlpha(alpha);
        for (int i = 0; i < binding.eqBandsContainer.getChildCount(); i++) {
            View child = binding.eqBandsContainer.getChildAt(i);
            if (child instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) child;
                for (int j = 0; j < group.getChildCount(); j++) {
                    group.getChildAt(j).setEnabled(enabled);
                }
            }
        }
        binding.seekbarBassBoost.setEnabled(enabled);
        binding.seekbarVirtualizer.setEnabled(enabled);
    }

    private static String formatDb(short millibels) {
        double db = millibels / 100.0;
        return String.format(Locale.US, "%+.1f dB", db);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
