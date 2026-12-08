package com.example.mymusic.fragments;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mymusic.R;
import com.example.mymusic.audio.AudioEngineBridge;
import com.example.mymusic.audio.LiveVisualizerProcessor;
import com.example.mymusic.databinding.FragmentSettingsBinding;
import com.example.mymusic.utils.PlaybackHost;
import com.example.mymusic.utils.PreferenceManager;
import com.example.mymusic.utils.SongActionsHelper;
import com.example.mymusic.viewmodels.SharedMusicViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.DateFormat;
import java.util.Date;

/**
 * Settings screen managing themes (Dark Neon / AMOLED / Light), profile, audio preferences,
 * permissions, library rescanning, and history clearing.
 */
public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;
    private SharedMusicViewModel viewModel;
    private PreferenceManager prefs;
    private boolean suppressListeners = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(SharedMusicViewModel.class);
        prefs = viewModel.getPreferenceManager();

        bindInitialState();
        setupListeners();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            updatePermissionSummary();
        }
    }

    private void bindInitialState() {
        suppressListeners = true;
        binding.txtSettingsProfileName.setText(prefs.getProfileName());

        int theme = prefs.getThemeMode();
        if (theme == PreferenceManager.THEME_AMOLED) {
            binding.radioThemeAmoled.setChecked(true);
        } else if (theme == PreferenceManager.THEME_LIGHT) {
            binding.radioThemeLight.setChecked(true);
        } else {
            binding.radioThemeDark.setChecked(true);
        }

        binding.switchVisualizer.setChecked(prefs.isVisualizerEnabled());
        binding.switchNotifications.setChecked(prefs.isNotificationsEnabled());
        updateSortSummary(viewModel.getSongSortOrder());
        updatePermissionSummary();
        suppressListeners = false;
    }

    private void setupListeners() {
        binding.btnSettingsBack.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).navigateBack();
            }
        });

        binding.rowProfileName.setOnClickListener(v -> showEditProfileDialog());

        binding.radioGroupTheme.setOnCheckedChangeListener((group, checkedId) -> {
            if (suppressListeners) return;
            int selected = PreferenceManager.THEME_DARK_NEON;
            if (checkedId == R.id.radio_theme_amoled) {
                selected = PreferenceManager.THEME_AMOLED;
            } else if (checkedId == R.id.radio_theme_light) {
                selected = PreferenceManager.THEME_LIGHT;
            }
            if (selected != prefs.getThemeMode()) {
                prefs.setThemeMode(selected);
                if (getActivity() instanceof PlaybackHost) {
                    ((PlaybackHost) getActivity()).applyThemeAndRecreate();
                }
            }
        });

        binding.rowOpenEqualizer.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).openEqualizer();
            }
        });

        binding.switchVisualizer.setOnCheckedChangeListener((btn, isChecked) -> {
            if (suppressListeners) return;
            prefs.setVisualizerEnabled(isChecked);
            LiveVisualizerProcessor processor = AudioEngineBridge.getInstance().getVisualizerProcessor();
            if (processor != null) {
                processor.setEnabled(isChecked);
            }
        });

        binding.switchNotifications.setOnCheckedChangeListener((btn, isChecked) -> {
            if (suppressListeners) return;
            prefs.setNotificationsEnabled(isChecked);
            if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED && getActivity() instanceof PlaybackHost) {
                    ((PlaybackHost) getActivity()).requestAudioOrNotificationPermissions();
                }
            }
        });

        binding.rowDefaultSort.setOnClickListener(v ->
                SongActionsHelper.showSortDialog(requireContext(), viewModel));

        viewModel.getSongSortOrderLiveData().observe(getViewLifecycleOwner(), this::updateSortSummary);

        binding.btnRescanLibrary.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).requestRescanLibrary();
            }
        });

        binding.btnManagePermissions.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).requestAudioOrNotificationPermissions();
            }
        });

        binding.btnClearPlaybackHistory.setOnClickListener(v -> {
            viewModel.clearPlaybackHistory();
            Toast.makeText(requireContext(), "Playback history cleared", Toast.LENGTH_SHORT).show();
        });

        binding.btnClearSearchHistorySettings.setOnClickListener(v -> {
            viewModel.clearSearchHistory();
            Toast.makeText(requireContext(), "Search history cleared", Toast.LENGTH_SHORT).show();
        });
    }

    private void updateSortSummary(int sortOrder) {
        if (binding == null) return;
        String[] labels = {
                "Title (A - Z)",
                "Title (Z - A)",
                "Artist (A - Z)",
                "Recently Added",
                "Duration (Longest)",
                "Most Played"
        };
        int safe = Math.max(0, Math.min(labels.length - 1, sortOrder));
        binding.txtSettingsSortSummary.setText(labels[safe]);
    }

    private void updatePermissionSummary() {
        boolean audioGranted;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            audioGranted = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_MEDIA_AUDIO)
                    == PackageManager.PERMISSION_GRANTED;
        } else {
            audioGranted = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
        }
        boolean notifGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;

        long lastScan = prefs.getLastScanTime();
        String scanText = lastScan > 0
                ? DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(lastScan))
                : "Never";

        binding.txtPermissionStatus.setText(
                "Audio Permission: " + (audioGranted ? "Granted" : "Denied")
                        + "\nNotification Permission: " + (notifGranted ? "Granted" : "Not Granted")
                        + "\nLast Library Scan: " + scanText
        );
    }

    private void showEditProfileDialog() {
        final EditText input = new EditText(requireContext());
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        input.setText(prefs.getProfileName());
        input.setSelection(input.getText().length());
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Edit Display Name")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    prefs.setProfileName(input.getText().toString());
                    if (binding != null) {
                        binding.txtSettingsProfileName.setText(prefs.getProfileName());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
