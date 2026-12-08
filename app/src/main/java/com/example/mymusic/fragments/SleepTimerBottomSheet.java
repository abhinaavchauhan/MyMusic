package com.example.mymusic.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mymusic.databinding.SheetSleepTimerBinding;
import com.example.mymusic.utils.SleepTimerManager;
import com.example.mymusic.utils.TimeUtils;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

/**
 * Bottom sheet for configuring preset, custom, or end-of-track sleep timers.
 */
public class SleepTimerBottomSheet extends BottomSheetDialogFragment {

    private SheetSleepTimerBinding binding;
    private final SleepTimerManager timerManager = SleepTimerManager.getInstance();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetSleepTimerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.chip10m.setOnClickListener(v -> startMinutes(10));
        binding.chip15m.setOnClickListener(v -> startMinutes(15));
        binding.chip30m.setOnClickListener(v -> startMinutes(30));
        binding.chip45m.setOnClickListener(v -> startMinutes(45));
        binding.chip60m.setOnClickListener(v -> startMinutes(60));
        binding.chipEndTrack.setOnClickListener(v -> {
            timerManager.setStopAtEndOfTrack(true);
            Toast.makeText(requireContext(), "Playback will pause after current track", Toast.LENGTH_SHORT).show();
            dismiss();
        });

        binding.btnStartCustomTimer.setOnClickListener(v -> {
            String raw = binding.editCustomMinutes.getText() != null
                    ? binding.editCustomMinutes.getText().toString().trim() : "";
            if (raw.isEmpty()) {
                Toast.makeText(requireContext(), "Enter minutes (1 - 240)", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                int mins = Integer.parseInt(raw);
                if (mins < 1 || mins > 240) {
                    Toast.makeText(requireContext(), "Enter between 1 and 240 minutes", Toast.LENGTH_SHORT).show();
                    return;
                }
                startMinutes(mins);
            } catch (NumberFormatException e) {
                Toast.makeText(requireContext(), "Invalid number", Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnCancelTimer.setOnClickListener(v -> {
            timerManager.cancel();
            Toast.makeText(requireContext(), "Sleep timer turned off", Toast.LENGTH_SHORT).show();
        });

        timerManager.getRemainingMs().observe(getViewLifecycleOwner(), ms -> updateStatusText());
        timerManager.getStopAtEndOfTrack().observe(getViewLifecycleOwner(), end -> updateStatusText());
    }

    private void startMinutes(int minutes) {
        timerManager.startTimer(minutes * 60_000L);
        Toast.makeText(requireContext(), "Sleep timer set for " + minutes + " min", Toast.LENGTH_SHORT).show();
        dismiss();
    }

    private void updateStatusText() {
        if (binding == null) return;
        Boolean endTrack = timerManager.getStopAtEndOfTrack().getValue();
        Long remaining = timerManager.getRemainingMs().getValue();
        if (endTrack != null && endTrack) {
            binding.txtTimerStatus.setText("Stops at end of current track");
            binding.btnCancelTimer.setEnabled(true);
        } else if (remaining != null && remaining > 0) {
            binding.txtTimerStatus.setText("Pauses in " + TimeUtils.formatCountdown(remaining));
            binding.btnCancelTimer.setEnabled(true);
        } else {
            binding.txtTimerStatus.setText("Timer off");
            binding.btnCancelTimer.setEnabled(false);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
