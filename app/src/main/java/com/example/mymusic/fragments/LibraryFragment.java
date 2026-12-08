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
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.mymusic.R;
import com.example.mymusic.adapters.CollectionAdapter;
import com.example.mymusic.adapters.PlaylistAdapter;
import com.example.mymusic.adapters.SongAdapter;
import com.example.mymusic.databinding.FragmentLibraryBinding;
import com.example.mymusic.models.AlbumItem;
import com.example.mymusic.models.ArtistItem;
import com.example.mymusic.models.FolderItem;
import com.example.mymusic.models.PlaylistWithDetails;
import com.example.mymusic.models.Song;
import com.example.mymusic.repositories.MusicRepository;
import com.example.mymusic.utils.PlaybackHost;
import com.example.mymusic.utils.PreferenceManager;
import com.example.mymusic.utils.SongActionsHelper;
import com.example.mymusic.viewmodels.SharedMusicViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Full-featured Library screen supporting All Songs, Liked, Playlists, Albums, Artists,
 * Folders, Recently Played, Most Played, and Downloads folder tracks.
 */
public class LibraryFragment extends Fragment {

    private static final int TAB_ALL = 0;
    private static final int TAB_LIKED = 1;
    private static final int TAB_PLAYLISTS = 2;
    private static final int TAB_ALBUMS = 3;
    private static final int TAB_ARTISTS = 4;
    private static final int TAB_FOLDERS = 5;
    private static final int TAB_RECENTLY_PLAYED = 6;
    private static final int TAB_MOST_PLAYED = 7;
    private static final int TAB_DOWNLOADS = 8;

    private FragmentLibraryBinding binding;
    private SharedMusicViewModel viewModel;

    private SongAdapter songAdapter;
    private PlaylistAdapter playlistAdapter;
    private CollectionAdapter collectionAdapter;

    private List<Song> allSongs = new ArrayList<>();
    private List<Song> likedSongs = new ArrayList<>();
    private List<Song> recentSongs = new ArrayList<>();
    private List<Song> mostPlayedSongs = new ArrayList<>();
    private List<Song> downloadSongs = new ArrayList<>();
    private List<PlaylistWithDetails> playlists = new ArrayList<>();

    private List<CollectionAdapter.Entry> cachedAlbumEntries;
    private List<CollectionAdapter.Entry> cachedArtistEntries;
    private List<CollectionAdapter.Entry> cachedFolderEntries;

    private List<Song> currentSongListForPlayAll = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLibraryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(SharedMusicViewModel.class);

        setupAdapters();
        setupControls();
        observeViewModel();
    }

    private void setupAdapters() {
        songAdapter = new SongAdapter();
        songAdapter.setOnItemClickListener(song -> {
            List<Song> list = songAdapter.getCurrentList();
            int idx = list.indexOf(song);
            viewModel.playQueue(list, Math.max(0, idx), viewModel.getPreferenceManager().isShuffleEnabled());
        });
        songAdapter.setOnFavoriteClickListener(song -> viewModel.toggleFavorite(song));
        songAdapter.setOnOptionsClickListener((song, anchor) ->
                SongActionsHelper.showSongOptionsMenu(
                        requireContext(), anchor, song, viewModel,
                        getActivity() instanceof PlaybackHost ? (PlaybackHost) getActivity() : null,
                        null));

        playlistAdapter = new PlaylistAdapter();
        playlistAdapter.setOnPlaylistClickListener(new PlaylistAdapter.OnPlaylistClickListener() {
            @Override
            public void onPlaylistClick(PlaylistWithDetails playlist) {
                if (getActivity() instanceof PlaybackHost) {
                    ((PlaybackHost) getActivity()).openCollectionDetail(
                            CollectionDetailFragment.MODE_PLAYLIST,
                            playlist.id,
                            playlist.name,
                            playlist.songCount == 1 ? "1 track" : playlist.songCount + " tracks",
                            null
                    );
                }
            }

            @Override
            public void onPlaylistOptionsClick(PlaylistWithDetails playlist, View anchor) {
                showPlaylistPopupMenu(playlist, anchor);
            }
        });

        collectionAdapter = new CollectionAdapter();
        collectionAdapter.setOnEntryClickListener(entry -> {
            if (!(getActivity() instanceof PlaybackHost)) return;
            PlaybackHost host = (PlaybackHost) getActivity();
            if (entry.payload instanceof AlbumItem) {
                AlbumItem a = (AlbumItem) entry.payload;
                host.openCollectionDetail(CollectionDetailFragment.MODE_ALBUM, a.albumId,
                        a.albumName, a.artistName + " · " + a.songCount + " tracks", null);
            } else if (entry.payload instanceof ArtistItem) {
                ArtistItem ar = (ArtistItem) entry.payload;
                host.openCollectionDetail(CollectionDetailFragment.MODE_ARTIST, 0L,
                        ar.artistName, ar.albumCount + " albums · " + ar.songCount + " tracks", ar.artistName);
            } else if (entry.payload instanceof FolderItem) {
                FolderItem f = (FolderItem) entry.payload;
                host.openCollectionDetail(CollectionDetailFragment.MODE_FOLDER, 0L,
                        f.folderName, f.folderPath, f.folderPath);
            }
        });

        binding.recyclerViewLibrary.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerViewLibrary.setHasFixedSize(true);
        binding.recyclerViewLibrary.setItemViewCacheSize(20);
        binding.recyclerViewLibrary.setAdapter(songAdapter);
    }

    private void setupControls() {
        binding.btnLibraryBack.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).navigateBack();
            }
        });

        binding.btnAddPlaylist.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).showCreatePlaylistDialog(null);
            }
        });

        binding.btnLibrarySort.setOnClickListener(v -> {
            int tab = binding.libraryTabs.getSelectedTabPosition();
            if (tab == TAB_PLAYLISTS) {
                showPlaylistSortDialog();
            } else {
                SongActionsHelper.showSortDialog(requireContext(), viewModel);
            }
        });

        binding.btnLibraryPlayAll.setOnClickListener(v -> {
            if (!currentSongListForPlayAll.isEmpty()) {
                viewModel.playQueue(currentSongListForPlayAll, 0, false);
            }
        });

        binding.btnLibraryShuffle.setOnClickListener(v -> {
            if (!currentSongListForPlayAll.isEmpty()) {
                int idx = (int) (Math.random() * currentSongListForPlayAll.size());
                viewModel.playQueue(currentSongListForPlayAll, idx, true);
            }
        });

        binding.libraryTabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                renderSelectedTab();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                renderSelectedTab();
            }
        });
    }

    private void observeViewModel() {
        viewModel.getAllLocalSongs().observe(getViewLifecycleOwner(), songs -> {
            allSongs = songs != null ? songs : new ArrayList<>();
            cachedAlbumEntries = null;
            cachedArtistEntries = null;
            cachedFolderEntries = null;
            int tab = binding.libraryTabs.getSelectedTabPosition();
            if (tab <= TAB_ALL || tab == TAB_ALBUMS || tab == TAB_ARTISTS || tab == TAB_FOLDERS) {
                renderSelectedTab();
            }
        });
        viewModel.getFavoriteSongs().observe(getViewLifecycleOwner(), songs -> {
            likedSongs = songs != null ? songs : new ArrayList<>();
            if (binding.libraryTabs.getSelectedTabPosition() == TAB_LIKED) {
                renderSelectedTab();
            }
        });
        viewModel.getRecentlyPlayedSongs().observe(getViewLifecycleOwner(), songs -> {
            recentSongs = songs != null ? songs : new ArrayList<>();
            if (binding.libraryTabs.getSelectedTabPosition() == TAB_RECENTLY_PLAYED) {
                renderSelectedTab();
            }
        });
        viewModel.getMostPlayedSongs().observe(getViewLifecycleOwner(), songs -> {
            mostPlayedSongs = songs != null ? songs : new ArrayList<>();
            if (binding.libraryTabs.getSelectedTabPosition() == TAB_MOST_PLAYED) {
                renderSelectedTab();
            }
        });
        viewModel.getDownloadFolderSongs().observe(getViewLifecycleOwner(), songs -> {
            downloadSongs = songs != null ? songs : new ArrayList<>();
            if (binding.libraryTabs.getSelectedTabPosition() == TAB_DOWNLOADS) {
                renderSelectedTab();
            }
        });
        viewModel.getPlaylistsWithDetails().observe(getViewLifecycleOwner(), list -> {
            playlists = list != null ? list : new ArrayList<>();
            if (binding.libraryTabs.getSelectedTabPosition() == TAB_PLAYLISTS) {
                renderSelectedTab();
            }
        });
        viewModel.getSongSortOrderLiveData().observe(getViewLifecycleOwner(), order -> {
            int tab = binding.libraryTabs.getSelectedTabPosition();
            if (tab <= TAB_ALL || tab == TAB_LIKED || tab == TAB_DOWNLOADS) {
                renderSelectedTab();
            }
        });
        viewModel.getCurrentPlayingSong().observe(getViewLifecycleOwner(), song ->
                songAdapter.setActiveSongId(song != null ? song.id : -1L));
    }

    private void renderSelectedTab() {
        if (binding == null) return;
        int tab = binding.libraryTabs.getSelectedTabPosition();
        if (tab < 0) tab = TAB_ALL;

        if (tab == TAB_PLAYLISTS) {
            renderPlaylistsTab();
        } else if (tab == TAB_ALBUMS) {
            renderAlbumsTab();
        } else if (tab == TAB_ARTISTS) {
            renderArtistsTab();
        } else if (tab == TAB_FOLDERS) {
            renderFoldersTab();
        } else {
            List<Song> source;
            String emptyMsg;
            boolean applyUserSort = true;
            switch (tab) {
                case TAB_LIKED:
                    source = likedSongs;
                    emptyMsg = "No liked songs yet. Tap the heart on any track to save it here.";
                    break;
                case TAB_RECENTLY_PLAYED:
                    source = recentSongs;
                    emptyMsg = "No recently played tracks yet.";
                    applyUserSort = false;
                    break;
                case TAB_MOST_PLAYED:
                    source = mostPlayedSongs;
                    emptyMsg = "No play history yet. Play tracks to see your favorites here.";
                    applyUserSort = false;
                    break;
                case TAB_DOWNLOADS:
                    source = downloadSongs;
                    emptyMsg = "No local audio files found in your Downloads folder.";
                    break;
                case TAB_ALL:
                default:
                    source = allSongs;
                    emptyMsg = "No local songs found. Grant storage permission or rescan in Settings.";
                    break;
            }
            List<Song> finalSongs = applyUserSort
                    ? MusicRepository.sortSongs(source, viewModel.getSongSortOrder())
                    : new ArrayList<>(source);
            currentSongListForPlayAll = finalSongs;

            if (binding.recyclerViewLibrary.getAdapter() != songAdapter) {
                binding.recyclerViewLibrary.setAdapter(songAdapter);
            }
            songAdapter.submitList(finalSongs);

            boolean empty = finalSongs.isEmpty();
            binding.btnLibraryPlayAll.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.btnLibraryShuffle.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.txtLibraryCount.setText(finalSongs.size() == 1 ? "1 song" : finalSongs.size() + " songs");
            binding.txtLibraryEmpty.setText(emptyMsg);
            binding.txtLibraryEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.recyclerViewLibrary.setVisibility(empty ? View.GONE : View.VISIBLE);
        }
    }

    private void renderPlaylistsTab() {
        List<PlaylistWithDetails> sorted = new ArrayList<>(playlists);
        int sortMode = viewModel.getPreferenceManager().getPlaylistSortOrder();
        if (sortMode == PreferenceManager.PLAYLIST_SORT_TITLE) {
            sorted.sort((a, b) -> String.valueOf(a.name).compareToIgnoreCase(String.valueOf(b.name)));
        } else if (sortMode == PreferenceManager.PLAYLIST_SORT_DATE_DESC) {
            sorted.sort((a, b) -> Long.compare(b.dateCreated, a.dateCreated));
        }

        if (binding.recyclerViewLibrary.getAdapter() != playlistAdapter) {
            binding.recyclerViewLibrary.setAdapter(playlistAdapter);
        }
        playlistAdapter.submitList(sorted);
        currentSongListForPlayAll = Collections.emptyList();
        binding.btnLibraryPlayAll.setVisibility(View.GONE);
        binding.btnLibraryShuffle.setVisibility(View.GONE);
        binding.txtLibraryCount.setText(sorted.size() == 1 ? "1 playlist" : sorted.size() + " playlists");
        boolean empty = sorted.isEmpty();
        binding.txtLibraryEmpty.setText("No playlists yet. Tap + in the top bar to create one.");
        binding.txtLibraryEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.recyclerViewLibrary.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void renderAlbumsTab() {
        if (cachedAlbumEntries == null) {
            List<AlbumItem> albums = MusicRepository.groupAlbums(allSongs);
            List<CollectionAdapter.Entry> entries = new ArrayList<>(albums.size());
            for (AlbumItem a : albums) {
                entries.add(new CollectionAdapter.Entry(
                        "lib_alb_" + a.albumId, a.albumName, a.artistName,
                        a.artworkUri, a.songCount, R.drawable.ic_album, a));
            }
            cachedAlbumEntries = entries;
        }
        showCollectionList(cachedAlbumEntries, "album", "No albums found in your local library.");
    }

    private void renderArtistsTab() {
        if (cachedArtistEntries == null) {
            List<ArtistItem> artists = MusicRepository.groupArtists(allSongs);
            List<CollectionAdapter.Entry> entries = new ArrayList<>(artists.size());
            for (ArtistItem ar : artists) {
                entries.add(new CollectionAdapter.Entry(
                        "lib_art_" + ar.artistName, ar.artistName,
                        ar.albumCount + (ar.albumCount == 1 ? " album" : " albums"),
                        ar.artworkUri, ar.songCount, R.drawable.ic_person, ar));
            }
            cachedArtistEntries = entries;
        }
        showCollectionList(cachedArtistEntries, "artist", "No artists found in your local library.");
    }

    private void renderFoldersTab() {
        if (cachedFolderEntries == null) {
            List<FolderItem> folders = MusicRepository.groupFolders(allSongs);
            List<CollectionAdapter.Entry> entries = new ArrayList<>(folders.size());
            for (FolderItem f : folders) {
                entries.add(new CollectionAdapter.Entry(
                        "lib_fld_" + f.folderPath, f.folderName, f.folderPath,
                        null, f.songCount, R.drawable.ic_folder, f));
            }
            cachedFolderEntries = entries;
        }
        showCollectionList(cachedFolderEntries, "folder", "No audio folders found.");
    }

    private void showCollectionList(List<CollectionAdapter.Entry> entries, String singularLabel, String emptyMsg) {
        if (binding.recyclerViewLibrary.getAdapter() != collectionAdapter) {
            binding.recyclerViewLibrary.setAdapter(collectionAdapter);
        }
        collectionAdapter.submitList(entries);
        currentSongListForPlayAll = Collections.emptyList();
        binding.btnLibraryPlayAll.setVisibility(View.GONE);
        binding.btnLibraryShuffle.setVisibility(View.GONE);
        binding.txtLibraryCount.setText(entries.size() == 1 ? "1 " + singularLabel : entries.size() + " " + singularLabel + "s");
        boolean empty = entries.isEmpty();
        binding.txtLibraryEmpty.setText(emptyMsg);
        binding.txtLibraryEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.recyclerViewLibrary.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void showPlaylistPopupMenu(PlaylistWithDetails playlist, View anchor) {
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        popup.getMenu().add(0, 1, 0, "Open Playlist");
        popup.getMenu().add(0, 2, 1, "Rename");
        popup.getMenu().add(0, 3, 2, "Delete");
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == 1 && getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).openCollectionDetail(
                        CollectionDetailFragment.MODE_PLAYLIST, playlist.id, playlist.name,
                        playlist.songCount + " tracks", null);
                return true;
            } else if (id == 2) {
                showRenamePlaylistDialog(playlist);
                return true;
            } else if (id == 3) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Delete Playlist")
                        .setMessage("Delete \"" + playlist.name + "\"? Your local audio files will not be deleted.")
                        .setPositiveButton("Delete", (d, w) -> viewModel.deletePlaylist(playlist.id))
                        .setNegativeButton("Cancel", null)
                        .show();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showRenamePlaylistDialog(PlaylistWithDetails playlist) {
        final EditText input = new EditText(requireContext());
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});
        input.setText(playlist.name);
        input.setSelection(input.getText().length());
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Rename Playlist")
                .setView(input)
                .setPositiveButton("Rename", (d, w) -> {
                    String newName = input.getText().toString().trim();
                    if (!newName.isEmpty()) {
                        viewModel.renamePlaylist(playlist.id, newName);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showPlaylistSortDialog() {
        String[] options = {"Custom / Default", "Name (A - Z)", "Newest First"};
        int current = viewModel.getPreferenceManager().getPlaylistSortOrder();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Sort Playlists")
                .setSingleChoiceItems(options, current, (d, which) -> {
                    viewModel.getPreferenceManager().setPlaylistSortOrder(which);
                    renderSelectedTab();
                    d.dismiss();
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
