package com.example.mymusic.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.session.MediaController;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.mymusic.adapters.LyricsAdapter;
import com.example.mymusic.databinding.SheetLyricsBinding;
import com.example.mymusic.models.Song;
import com.example.mymusic.utils.LyricsParser;
import com.example.mymusic.utils.PlaybackHost;
import com.example.mymusic.viewmodels.SharedMusicViewModel;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Bottom sheet displaying synced (.lrc) or embedded lyrics with live line highlighting and tap-to-seek.
 */
public class LyricsBottomSheet extends BottomSheetDialogFragment {

    private SheetLyricsBinding binding;
    private LyricsAdapter adapter;
    private SharedMusicViewModel viewModel;
    private LyricsParser.LyricsResult currentResult;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private int lastHighlightedIndex = -1;

    private final Runnable syncRunnable = new Runnable() {
        @Override
        public void run() {
            if (binding != null && currentResult != null && currentResult.isSynced) {
                MediaController controller = getController();
                if (controller != null) {
                    long pos = controller.getCurrentPosition();
                    int idx = LyricsParser.findActiveLineIndex(currentResult.lines, pos);
                    if (idx != lastHighlightedIndex) {
                        lastHighlightedIndex = idx;
                        adapter.setActiveLineIndex(idx);
                        if (idx >= 0) {
                            binding.recyclerLyrics.smoothScrollToPosition(idx);
                        }
                    }
                }
                mainHandler.postDelayed(this, 300);
            }
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetLyricsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(SharedMusicViewModel.class);

        adapter = new LyricsAdapter();
        binding.recyclerLyrics.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerLyrics.setAdapter(adapter);
        adapter.setOnLineClickListener(line -> {
            if (line.isSynced && line.timestampMs >= 0) {
                MediaController controller = getController();
                if (controller != null) {
                    controller.seekTo(line.timestampMs);
                }
            }
        });

        viewModel.getCurrentPlayingSong().observe(getViewLifecycleOwner(), this::loadLyricsForSong);
    }

    private void loadLyricsForSong(@Nullable Song song) {
        mainHandler.removeCallbacks(syncRunnable);
        lastHighlightedIndex = -1;
        if (song == null) {
            binding.txtLyricsSongTitle.setText("Lyrics");
            binding.txtLyricsSource.setText("No track selected");
            binding.txtEmptyLyrics.setVisibility(View.VISIBLE);
            binding.recyclerLyrics.setVisibility(View.GONE);
            return;
        }
        binding.txtLyricsSongTitle.setText(song.title);
        binding.txtLyricsSource.setText("Scanning local .lrc & embedded tags...");
        String path = song.data;
        ioExecutor.execute(() -> {
            LyricsParser.LyricsResult result = LyricsParser.loadLyricsForAudioPath(path);
            mainHandler.post(() -> {
                if (binding == null) return;
                currentResult = result;
                if (result.isEmpty()) {
                    binding.txtLyricsSource.setText("Offline Lyrics");
                    binding.txtEmptyLyrics.setVisibility(View.VISIBLE);
                    binding.recyclerLyrics.setVisibility(View.GONE);
                } else {
                    binding.txtLyricsSource.setText(result.sourceLabel
                            + (result.isSynced ? " · Tap any line to seek" : ""));
                    binding.txtEmptyLyrics.setVisibility(View.GONE);
                    binding.recyclerLyrics.setVisibility(View.VISIBLE);
                    adapter.submitLines(result.lines);
                    if (result.isSynced) {
                        mainHandler.post(syncRunnable);
                    }
                }
            });
        });
    }

    @Nullable
    private MediaController getController() {
        if (getActivity() instanceof PlaybackHost) {
            return ((PlaybackHost) getActivity()).getPlaybackController();
        }
        return null;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mainHandler.removeCallbacks(syncRunnable);
        binding = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        ioExecutor.shutdownNow();
    }
}
