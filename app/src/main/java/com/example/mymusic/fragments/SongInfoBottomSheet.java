package com.example.mymusic.fragments;

import android.content.ContentUris;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.example.mymusic.databinding.SheetSongInfoBinding;
import com.example.mymusic.models.Song;
import com.example.mymusic.utils.PlaybackHost;
import com.example.mymusic.utils.TimeUtils;
import com.example.mymusic.viewmodels.SharedMusicViewModel;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.List;

/**
 * Bottom sheet displaying detailed audio metadata, file info, and quick actions for a track.
 */
public class SongInfoBottomSheet extends BottomSheetDialogFragment {

    private static final String ARG_SONG_ID = "arg_song_id";
    private SheetSongInfoBinding binding;
    private Song targetSong;

    public static SongInfoBottomSheet newInstance(long songId) {
        SongInfoBottomSheet sheet = new SongInfoBottomSheet();
        Bundle args = new Bundle();
        args.putLong(ARG_SONG_ID, songId);
        sheet.setArguments(args);
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetSongInfoBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        long songId = getArguments() != null ? getArguments().getLong(ARG_SONG_ID, -1L) : -1L;
        SharedMusicViewModel viewModel = new ViewModelProvider(requireActivity()).get(SharedMusicViewModel.class);

        List<Song> songs = viewModel.getAllLocalSongs().getValue();
        if (songs != null) {
            for (Song s : songs) {
                if (s.id == songId) {
                    targetSong = s;
                    break;
                }
            }
        }
        if (targetSong == null) {
            Song current = viewModel.getCurrentPlayingSong().getValue();
            if (current != null && current.id == songId) {
                targetSong = current;
            }
        }

        if (targetSong == null) {
            dismiss();
            return;
        }

        binding.infoTitle.setText(targetSong.title);
        String audioSpec = readAudioFormatSummary(targetSong.id, targetSong.data);
        StringBuilder details = new StringBuilder();
        details.append("Artist: ").append(targetSong.artist).append("\n");
        details.append("Album: ").append(targetSong.album).append("\n");
        details.append("Duration: ").append(TimeUtils.formatDuration(targetSong.duration)).append("\n");
        if (targetSong.year > 0) {
            details.append("Year: ").append(targetSong.year).append("\n");
        }
        if (targetSong.trackNumber > 0) {
            details.append("Track #: ").append(targetSong.trackNumber % 1000).append("\n");
        }
        details.append("File Size: ").append(TimeUtils.formatFileSize(targetSong.size)).append("\n");
        if (!audioSpec.isEmpty()) {
            details.append("Audio Format: ").append(audioSpec).append("\n");
        }
        details.append("Play Count: ").append(targetSong.playCount).append("\n");
        details.append("Folder: ").append(targetSong.folderName != null ? targetSong.folderName : "-").append("\n");
        details.append("Path: ").append(targetSong.data != null ? targetSong.data : "-");

        binding.infoDetails.setText(details.toString());

        binding.btnInfoAddPlaylist.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                dismiss();
                ((PlaybackHost) getActivity()).openAddToPlaylist(targetSong);
            }
        });

        binding.btnInfoShare.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                dismiss();
                ((PlaybackHost) getActivity()).shareSong(targetSong);
            }
        });
    }

    private String readAudioFormatSummary(long songId, String path) {
        MediaExtractor extractor = new MediaExtractor();
        try {
            boolean set = false;
            if (path != null && !path.isEmpty()) {
                try {
                    extractor.setDataSource(path);
                    set = true;
                } catch (Exception ignored) {
                }
            }
            if (!set && songId > 0 && getContext() != null) {
                Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId);
                extractor.setDataSource(getContext(), uri, null);
                set = true;
            }
            if (!set) return "";
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat fmt = extractor.getTrackFormat(i);
                String mime = fmt.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    StringBuilder sb = new StringBuilder(mime.replace("audio/", "").toUpperCase(java.util.Locale.ROOT));
                    if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sb.append(" · ").append(fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)).append(" Hz");
                    }
                    if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        int ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                        sb.append(" · ").append(ch == 1 ? "Mono" : (ch == 2 ? "Stereo" : ch + "ch"));
                    }
                    if (fmt.containsKey(MediaFormat.KEY_BIT_RATE)) {
                        sb.append(" · ").append(fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000).append(" kbps");
                    }
                    return sb.toString();
                }
            }
        } catch (Exception ignored) {
        } finally {
            try {
                extractor.release();
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
