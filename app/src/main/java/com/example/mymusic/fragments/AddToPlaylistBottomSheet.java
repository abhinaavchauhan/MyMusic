package com.example.mymusic.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.mymusic.adapters.PlaylistAdapter;
import com.example.mymusic.databinding.SheetAddToPlaylistBinding;
import com.example.mymusic.models.PlaylistWithDetails;
import com.example.mymusic.utils.PlaybackHost;
import com.example.mymusic.viewmodels.SharedMusicViewModel;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

/**
 * Bottom sheet allowing the user to add a song to an existing playlist or create a new one.
 */
public class AddToPlaylistBottomSheet extends BottomSheetDialogFragment {

    private static final String ARG_SONG_ID = "arg_song_id";
    private SheetAddToPlaylistBinding binding;
    private SharedMusicViewModel viewModel;
    private long songId = -1L;

    public static AddToPlaylistBottomSheet newInstance(long songId) {
        AddToPlaylistBottomSheet sheet = new AddToPlaylistBottomSheet();
        Bundle args = new Bundle();
        args.putLong(ARG_SONG_ID, songId);
        sheet.setArguments(args);
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetAddToPlaylistBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        songId = getArguments() != null ? getArguments().getLong(ARG_SONG_ID, -1L) : -1L;
        viewModel = new ViewModelProvider(requireActivity()).get(SharedMusicViewModel.class);

        PlaylistAdapter adapter = new PlaylistAdapter();
        binding.recyclerSheetPlaylists.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerSheetPlaylists.setAdapter(adapter);

        adapter.setOnPlaylistClickListener(new PlaylistAdapter.OnPlaylistClickListener() {
            @Override
            public void onPlaylistClick(PlaylistWithDetails playlist) {
                if (songId > 0) {
                    viewModel.addSongToPlaylist(playlist.id, songId);
                }
                dismiss();
            }

            @Override
            public void onPlaylistOptionsClick(PlaylistWithDetails playlist, View anchor) {
                onPlaylistClick(playlist);
            }
        });

        binding.btnNewPlaylistSheet.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                dismiss();
                ((PlaybackHost) getActivity()).showCreatePlaylistDialog(songId);
            }
        });

        viewModel.getPlaylistsWithDetails().observe(getViewLifecycleOwner(), playlists -> {
            boolean empty = playlists == null || playlists.isEmpty();
            binding.txtEmptyPlaylistsSheet.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.recyclerSheetPlaylists.setVisibility(empty ? View.GONE : View.VISIBLE);
            adapter.submitList(playlists);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
