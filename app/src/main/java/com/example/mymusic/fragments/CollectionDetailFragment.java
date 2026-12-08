package com.example.mymusic.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.mymusic.adapters.SongAdapter;
import com.example.mymusic.databinding.FragmentCollectionDetailBinding;
import com.example.mymusic.models.Song;
import com.example.mymusic.repositories.MusicRepository;
import com.example.mymusic.utils.PlaybackHost;
import com.example.mymusic.utils.PreferenceManager;
import com.example.mymusic.utils.SongActionsHelper;
import com.example.mymusic.utils.TimeUtils;
import com.example.mymusic.viewmodels.SharedMusicViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Detail screen for Playlists, Albums, Artists, and Folders with Play All, Shuffle,
 * and playlist editing (add/remove/sort/rename/delete).
 */
public class CollectionDetailFragment extends Fragment {

    public static final int MODE_PLAYLIST = 1;
    public static final int MODE_ALBUM = 2;
    public static final int MODE_ARTIST = 3;
    public static final int MODE_FOLDER = 4;

    private static final String ARG_MODE = "arg_mode";
    private static final String ARG_ID = "arg_id";
    private static final String ARG_TITLE = "arg_title";
    private static final String ARG_SUBTITLE = "arg_subtitle";
    private static final String ARG_KEY = "arg_key";

    private FragmentCollectionDetailBinding binding;
    private SharedMusicViewModel viewModel;
    private SongAdapter adapter;

    private int mode;
    private long collectionId;
    private String title;
    private String subtitle;
    private String extraKey;
    private List<Song> currentSongs = new ArrayList<>();

    public static CollectionDetailFragment newInstance(int mode, long id, String title,
                                                     String subtitle, @Nullable String extraKey) {
        CollectionDetailFragment f = new CollectionDetailFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_MODE, mode);
        args.putLong(ARG_ID, id);
        args.putString(ARG_TITLE, title);
        args.putString(ARG_SUBTITLE, subtitle);
        args.putString(ARG_KEY, extraKey);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCollectionDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = getArguments();
        mode = args != null ? args.getInt(ARG_MODE, MODE_ALBUM) : MODE_ALBUM;
        collectionId = args != null ? args.getLong(ARG_ID, 0L) : 0L;
        title = args != null ? args.getString(ARG_TITLE, "Collection") : "Collection";
        subtitle = args != null ? args.getString(ARG_SUBTITLE, "") : "";
        extraKey = args != null ? args.getString(ARG_KEY) : null;

        viewModel = new ViewModelProvider(requireActivity()).get(SharedMusicViewModel.class);

        binding.txtDetailTitle.setText(title);
        binding.txtDetailSubtitle.setText(subtitle);
        binding.btnDetailBack.setOnClickListener(v -> getParentFragmentManager().popBackStack());

        boolean isPlaylist = mode == MODE_PLAYLIST;
        binding.btnDetailAddSongs.setVisibility(isPlaylist ? View.VISIBLE : View.GONE);
        binding.btnDetailMore.setVisibility(isPlaylist ? View.VISIBLE : View.GONE);

        adapter = new SongAdapter();
        binding.recyclerDetailSongs.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerDetailSongs.setAdapter(adapter);

        adapter.setOnItemClickListener(song -> {
            int idx = currentSongs.indexOf(song);
            viewModel.playQueue(currentSongs, Math.max(0, idx), false);
        });
        adapter.setOnFavoriteClickListener(song -> viewModel.toggleFavorite(song));
        adapter.setOnOptionsClickListener((song, anchor) ->
                SongActionsHelper.showSongOptionsMenu(
                        requireContext(), anchor, song, viewModel,
                        getActivity() instanceof PlaybackHost ? (PlaybackHost) getActivity() : null,
                        isPlaylist ? collectionId : null));

        binding.btnDetailPlayAll.setOnClickListener(v -> {
            if (!currentSongs.isEmpty()) {
                viewModel.playQueue(currentSongs, 0, false);
            }
        });

        binding.btnDetailShuffle.setOnClickListener(v -> {
            if (!currentSongs.isEmpty()) {
                int idx = (int) (Math.random() * currentSongs.size());
                viewModel.playQueue(currentSongs, idx, true);
            }
        });

        binding.btnDetailAddSongs.setOnClickListener(v -> showAddSongsPickerDialog());
        binding.btnDetailMore.setOnClickListener(this::showPlaylistOptionsMenu);

        observeTracks();
    }

    private void observeTracks() {
        LiveData<List<Song>> source;
        switch (mode) {
            case MODE_PLAYLIST:
                source = viewModel.getSongsForPlaylist(collectionId);
                viewModel.getPlaylistById(collectionId).observe(getViewLifecycleOwner(), pl -> {
                    if (pl != null && binding != null) {
                        title = pl.name;
                        binding.txtDetailTitle.setText(pl.name);
                    }
                });
                break;
            case MODE_ARTIST:
                source = viewModel.getSongsByArtist(extraKey != null ? extraKey : title);
                break;
            case MODE_FOLDER:
                source = viewModel.getSongsByFolder(extraKey != null ? extraKey : "");
                break;
            case MODE_ALBUM:
            default:
                source = viewModel.getSongsByAlbum(collectionId);
                break;
        }

        source.observe(getViewLifecycleOwner(), songs -> {
            currentSongs = songs != null ? new ArrayList<>(songs) : new ArrayList<>();
            adapter.submitList(currentSongs);

            long totalDuration = 0L;
            for (Song s : currentSongs) {
                totalDuration += s.duration;
            }
            binding.txtDetailSubtitle.setText(currentSongs.size()
                    + (currentSongs.size() == 1 ? " track · " : " tracks · ")
                    + TimeUtils.formatDuration(totalDuration));

            boolean empty = currentSongs.isEmpty();
            binding.txtDetailEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.recyclerDetailSongs.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.btnDetailPlayAll.setEnabled(!empty);
            binding.btnDetailShuffle.setEnabled(!empty);
        });

        viewModel.getCurrentPlayingSong().observe(getViewLifecycleOwner(), song ->
                adapter.setActiveSongId(song != null ? song.id : -1L));
    }

    private void showAddSongsPickerDialog() {
        List<Song> all = viewModel.getAllLocalSongs().getValue();
        if (all == null || all.isEmpty()) {
            return;
        }
        String[] titles = new String[all.size()];
        boolean[] checked = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) {
            Song s = all.get(i);
            titles[i] = s.title + " — " + s.artist;
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Add Songs to " + title)
                .setMultiChoiceItems(titles, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Add Selected", (dialog, which) -> {
                    for (int i = 0; i < all.size(); i++) {
                        if (checked[i]) {
                            viewModel.addSongToPlaylist(collectionId, all.get(i).id);
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showPlaylistOptionsMenu(View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, "Sort by Title (A - Z)");
        menu.getMenu().add(0, 2, 1, "Sort by Artist");
        menu.getMenu().add(0, 3, 2, "Sort by Duration");
        menu.getMenu().add(0, 4, 3, "Rename Playlist");
        menu.getMenu().add(0, 5, 4, "Delete Playlist");
        menu.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 1) {
                viewModel.updatePlaylistSongOrder(collectionId,
                        MusicRepository.sortSongs(currentSongs, PreferenceManager.SORT_TITLE_ASC));
                return true;
            } else if (id == 2) {
                viewModel.updatePlaylistSongOrder(collectionId,
                        MusicRepository.sortSongs(currentSongs, PreferenceManager.SORT_ARTIST_ASC));
                return true;
            } else if (id == 3) {
                viewModel.updatePlaylistSongOrder(collectionId,
                        MusicRepository.sortSongs(currentSongs, PreferenceManager.SORT_DURATION_DESC));
                return true;
            } else if (id == 4) {
                showRenameDialog();
                return true;
            } else if (id == 5) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Delete Playlist")
                        .setMessage("Delete \"" + title + "\"?")
                        .setPositiveButton("Delete", (d, w) -> {
                            viewModel.deletePlaylist(collectionId);
                            getParentFragmentManager().popBackStack();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                return true;
            }
            return false;
        });
        menu.show();
    }

    private void showRenameDialog() {
        final EditText input = new EditText(requireContext());
        input.setText(title);
        input.setSelection(input.getText().length());
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Rename Playlist")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    String newName = input.getText().toString().trim();
                    if (!newName.isEmpty()) {
                        viewModel.renamePlaylist(collectionId, newName);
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
