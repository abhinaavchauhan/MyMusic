package com.example.mymusic.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.mymusic.R;
import com.example.mymusic.adapters.CollectionAdapter;
import com.example.mymusic.adapters.HorizontalCollectionAdapter;
import com.example.mymusic.adapters.HorizontalSongAdapter;
import com.example.mymusic.adapters.SongAdapter;
import com.example.mymusic.databinding.FragmentHomeBinding;
import com.example.mymusic.databinding.ItemHomeHeaderBinding;
import com.example.mymusic.models.AlbumItem;
import com.example.mymusic.models.ArtistItem;
import com.example.mymusic.models.PlaylistWithDetails;
import com.example.mymusic.models.Song;
import com.example.mymusic.repositories.MusicRepository;
import com.example.mymusic.utils.PlaybackHost;
import com.example.mymusic.utils.SleepTimerManager;
import com.example.mymusic.utils.SongActionsHelper;
import com.example.mymusic.utils.TimeUtils;
import com.example.mymusic.viewmodels.SharedMusicViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Offline Home dashboard featuring dynamic greeting, personalized profile, quick access,
 * recently played, most played, recently added, albums, artists, playlists, and filtered tracks.
 */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private ItemHomeHeaderBinding headerBinding;
    private SharedMusicViewModel viewModel;

    private SongAdapter songAdapter;
    private HorizontalSongAdapter recentAdapter;
    private HorizontalSongAdapter mostPlayedAdapter;
    private HorizontalSongAdapter recentAddedAdapter;
    private HorizontalCollectionAdapter albumsAdapter;
    private HorizontalCollectionAdapter artistsAdapter;
    private HorizontalCollectionAdapter playlistsAdapter;

    private List<Song> cachedAllSongs = new ArrayList<>();
    private Song featuredSong;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(SharedMusicViewModel.class);
        binding.homeRecyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.homeRecyclerView.setItemViewCacheSize(20);
        headerBinding = ItemHomeHeaderBinding.inflate(
                LayoutInflater.from(requireContext()), binding.homeRecyclerView, false);

        setupHeader();
        setupRecyclerViews();
        setupQuickActions();
        observeViewModel();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshHeaderIdentity();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            refreshHeaderIdentity();
        }
    }

    private void refreshHeaderIdentity() {
        if (binding != null && viewModel != null) {
            binding.txtGreeting.setText(TimeUtils.getGreeting());
            binding.txtProfileName.setText(viewModel.getPreferenceManager().getProfileName());
        }
    }

    private void setupHeader() {
        binding.txtGreeting.setText(TimeUtils.getGreeting());
        binding.txtProfileName.setText(viewModel.getPreferenceManager().getProfileName());

        View.OnClickListener profileEditListener = v -> showEditProfileDialog();
        binding.btnProfileAvatar.setOnClickListener(profileEditListener);
        binding.profileTextContainer.setOnClickListener(profileEditListener);

        binding.btnSearch.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).switchBottomTab(R.id.navigation_search);
            }
        });

        binding.btnHomeEqualizer.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).openEqualizer();
            }
        });

        binding.btnNotifications.setOnClickListener(v -> showNotificationCenterDialog());

        headerBinding.btnHomeSort.setOnClickListener(v ->
                SongActionsHelper.showSortDialog(requireContext(), viewModel));

        headerBinding.btnHomeRescan.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).requestRescanLibrary();
            }
        });

        binding.chipGroupCategories.setOnCheckedStateChangeListener((group, checkedIds) -> {
            int checkedId = (checkedIds != null && !checkedIds.isEmpty())
                    ? checkedIds.get(0)
                    : binding.chipGroupCategories.getCheckedChipId();
            applyCategoryFilter(checkedId);
            binding.homeRecyclerView.scrollToPosition(0);
        });
    }

    private void setupQuickActions() {
        headerBinding.btnPlayNow.setOnClickListener(v -> {
            if (featuredSong != null) {
                viewModel.playSong(featuredSong);
            } else if (!cachedAllSongs.isEmpty()) {
                viewModel.playQueue(cachedAllSongs, 0, false);
            }
        });

        headerBinding.btnShuffleAll.setOnClickListener(v -> {
            if (!cachedAllSongs.isEmpty()) {
                int start = (int) (Math.random() * cachedAllSongs.size());
                viewModel.playQueue(cachedAllSongs, start, true);
            }
        });

        headerBinding.cardQuickLiked.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).switchBottomTab(R.id.navigation_library);
            }
        });

        headerBinding.cardQuickPlaylists.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).switchBottomTab(R.id.navigation_library);
            }
        });
    }

    private void setupRecyclerViews() {
        songAdapter = new SongAdapter();
        binding.homeRecyclerView.setAdapter(new ConcatAdapter(
                new SingleHeaderAdapter(headerBinding.getRoot()), songAdapter));

        songAdapter.setOnItemClickListener(song -> {
            List<Song> displayed = songAdapter.getCurrentList();
            int idx = displayed.indexOf(song);
            if (idx >= 0) {
                viewModel.playQueue(displayed, idx, viewModel.getPreferenceManager().isShuffleEnabled());
            } else {
                viewModel.playSong(song);
            }
        });
        songAdapter.setOnFavoriteClickListener(song -> viewModel.toggleFavorite(song));
        songAdapter.setOnOptionsClickListener((song, anchor) ->
                SongActionsHelper.showSongOptionsMenu(
                        requireContext(),
                        anchor,
                        song,
                        viewModel,
                        getActivity() instanceof PlaybackHost ? (PlaybackHost) getActivity() : null,
                        null
                ));

        recentAdapter = createHorizontalSongAdapter(headerBinding.recyclerRecentlyPlayed);
        mostPlayedAdapter = createHorizontalSongAdapter(headerBinding.recyclerMostPlayed);
        recentAddedAdapter = createHorizontalSongAdapter(headerBinding.recyclerRecentlyAdded);

        albumsAdapter = createHorizontalCollectionAdapter(headerBinding.recyclerHomeAlbums, entry -> {
            if (getActivity() instanceof PlaybackHost && entry.payload instanceof AlbumItem) {
                AlbumItem album = (AlbumItem) entry.payload;
                ((PlaybackHost) getActivity()).openCollectionDetail(
                        CollectionDetailFragment.MODE_ALBUM,
                        album.albumId,
                        album.albumName,
                        album.artistName + " · " + album.songCount + " tracks",
                        null
                );
            }
        });

        artistsAdapter = createHorizontalCollectionAdapter(headerBinding.recyclerHomeArtists, entry -> {
            if (getActivity() instanceof PlaybackHost && entry.payload instanceof ArtistItem) {
                ArtistItem artist = (ArtistItem) entry.payload;
                ((PlaybackHost) getActivity()).openCollectionDetail(
                        CollectionDetailFragment.MODE_ARTIST,
                        0L,
                        artist.artistName,
                        artist.albumCount + " albums · " + artist.songCount + " tracks",
                        artist.artistName
                );
            }
        });

        playlistsAdapter = createHorizontalCollectionAdapter(headerBinding.recyclerHomePlaylists, entry -> {
            if (getActivity() instanceof PlaybackHost && entry.payload instanceof PlaylistWithDetails) {
                PlaylistWithDetails pl = (PlaylistWithDetails) entry.payload;
                ((PlaybackHost) getActivity()).openCollectionDetail(
                        CollectionDetailFragment.MODE_PLAYLIST,
                        pl.id,
                        pl.name,
                        pl.songCount + " tracks",
                        null
                );
            }
        });
    }

    private HorizontalSongAdapter createHorizontalSongAdapter(androidx.recyclerview.widget.RecyclerView rv) {
        HorizontalSongAdapter adapter = new HorizontalSongAdapter();
        rv.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        rv.setHasFixedSize(true);
        rv.setAdapter(adapter);
        adapter.setOnSongClickListener((song, pos) ->
                viewModel.playQueue(adapter.getCurrentList(), pos, false));
        return adapter;
    }

    private HorizontalCollectionAdapter createHorizontalCollectionAdapter(
            androidx.recyclerview.widget.RecyclerView rv,
            CollectionAdapter.OnEntryClickListener clickListener) {
        HorizontalCollectionAdapter adapter = new HorizontalCollectionAdapter();
        rv.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        rv.setHasFixedSize(true);
        rv.setAdapter(adapter);
        adapter.setOnEntryClickListener(clickListener);
        return adapter;
    }

    private void observeViewModel() {
        viewModel.getAllLocalSongs().observe(getViewLifecycleOwner(), songs -> {
            cachedAllSongs = songs != null ? songs : new ArrayList<>();
            updateFeaturedBanner(cachedAllSongs);
            updateAlbumsAndArtists(cachedAllSongs);
            applyCategoryFilter();
        });

        viewModel.getSongSortOrderLiveData().observe(getViewLifecycleOwner(), order -> applyCategoryFilter());

        viewModel.getFavoriteSongs().observe(getViewLifecycleOwner(), favs -> {
            int count = favs != null ? favs.size() : 0;
            headerBinding.txtQuickLikedCount.setText(count == 1 ? "1 song" : count + " songs");
        });

        viewModel.getPlaylistsWithDetails().observe(getViewLifecycleOwner(), playlists -> {
            int count = playlists != null ? playlists.size() : 0;
            headerBinding.txtQuickPlaylistsCount.setText(count == 1 ? "1 list" : count + " lists");
            if (playlists == null || playlists.isEmpty()) {
                headerBinding.sectionPlaylists.setVisibility(View.GONE);
            } else {
                headerBinding.sectionPlaylists.setVisibility(View.VISIBLE);
                List<CollectionAdapter.Entry> entries = new ArrayList<>();
                for (PlaylistWithDetails p : playlists) {
                    entries.add(new CollectionAdapter.Entry(
                            "pl_" + p.id,
                            p.name,
                            p.songCount == 1 ? "1 track" : p.songCount + " tracks",
                            p.getDisplayArtworkUri(),
                            p.songCount,
                            R.drawable.ic_library,
                            p
                    ));
                }
                playlistsAdapter.submitList(entries);
            }
        });

        viewModel.getRecentlyPlayedSongs().observe(getViewLifecycleOwner(), songs -> {
            boolean show = songs != null && !songs.isEmpty();
            headerBinding.sectionRecentlyPlayed.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) recentAdapter.submitList(songs);
        });

        viewModel.getMostPlayedSongs().observe(getViewLifecycleOwner(), songs -> {
            boolean show = songs != null && !songs.isEmpty();
            headerBinding.sectionMostPlayed.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) mostPlayedAdapter.submitList(songs);
        });

        viewModel.getRecentlyAddedSongs().observe(getViewLifecycleOwner(), songs -> {
            boolean show = songs != null && !songs.isEmpty();
            headerBinding.sectionRecentlyAdded.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) recentAddedAdapter.submitList(songs);
        });

        viewModel.getCurrentPlayingSong().observe(getViewLifecycleOwner(), song ->
                songAdapter.setActiveSongId(song != null ? song.id : -1L));
    }

    private void updateFeaturedBanner(List<Song> songs) {
        if (headerBinding == null) return;
        if (songs == null || songs.isEmpty()) {
            featuredSong = null;
            headerBinding.bannerTitle.setText("Your Offline Music");
            headerBinding.bannerSubtitle.setText("Scan local storage to begin");
            Glide.with(headerBinding.bannerArtwork).clear(headerBinding.bannerArtwork);
            headerBinding.bannerArtwork.setImageResource(R.drawable.ic_music_note);
            return;
        }
        // Pick most played or first song as featured
        Song pick = songs.get(0);
        for (Song s : songs) {
            if (s.playCount > pick.playCount) {
                pick = s;
            }
        }
        featuredSong = pick;
        headerBinding.bannerTitle.setText(pick.title);
        headerBinding.bannerSubtitle.setText(pick.artist + " · " + pick.album);
        if (pick.artworkUri != null && !pick.artworkUri.isEmpty()) {
            Glide.with(headerBinding.bannerArtwork)
                    .load(pick.artworkUri)
                    .override(640, 360)
                    .dontAnimate()
                    .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                    .placeholder(R.drawable.ic_music_note)
                    .error(R.drawable.ic_music_note)
                    .into(headerBinding.bannerArtwork);
        } else {
            Glide.with(headerBinding.bannerArtwork).clear(headerBinding.bannerArtwork);
            headerBinding.bannerArtwork.setImageResource(R.drawable.ic_music_note);
        }
    }

    private void updateAlbumsAndArtists(List<Song> songs) {
        if (headerBinding == null) return;
        List<AlbumItem> albums = MusicRepository.groupAlbums(songs);
        headerBinding.sectionAlbums.setVisibility(albums.isEmpty() ? View.GONE : View.VISIBLE);
        List<CollectionAdapter.Entry> albumEntries = new ArrayList<>();
        for (int i = 0; i < Math.min(albums.size(), 15); i++) {
            AlbumItem a = albums.get(i);
            albumEntries.add(new CollectionAdapter.Entry(
                    "alb_" + a.albumId,
                    a.albumName,
                    a.artistName,
                    a.artworkUri,
                    a.songCount,
                    R.drawable.ic_album,
                    a
            ));
        }
        albumsAdapter.submitList(albumEntries);

        List<ArtistItem> artists = MusicRepository.groupArtists(songs);
        headerBinding.sectionArtists.setVisibility(artists.isEmpty() ? View.GONE : View.VISIBLE);
        List<CollectionAdapter.Entry> artistEntries = new ArrayList<>();
        for (int i = 0; i < Math.min(artists.size(), 15); i++) {
            ArtistItem ar = artists.get(i);
            artistEntries.add(new CollectionAdapter.Entry(
                    "art_" + ar.artistName,
                    ar.artistName,
                    ar.songCount == 1 ? "1 track" : ar.songCount + " tracks",
                    ar.artworkUri,
                    ar.songCount,
                    R.drawable.ic_person,
                    ar
            ));
        }
        artistsAdapter.submitList(artistEntries);
    }

    private void applyCategoryFilter() {
        applyCategoryFilter(binding.chipGroupCategories.getCheckedChipId());
    }

    private void applyCategoryFilter(int checkedId) {
        if (binding == null || headerBinding == null) return;
        if (checkedId == View.NO_ID) {
            checkedId = R.id.chip_cat_all;
        }
        boolean isAllFilter = (checkedId == R.id.chip_cat_all);
        headerBinding.homeDashboardSections.setVisibility(isAllFilter ? View.VISIBLE : View.GONE);

        List<Song> filtered = new ArrayList<>();
        String heading = "All Tracks";

        if (checkedId == R.id.chip_cat_liked) {
            heading = "Liked Tracks";
            for (Song s : cachedAllSongs) {
                if (s.isFavorite) filtered.add(s);
            }
        } else if (checkedId == R.id.chip_cat_recent) {
            heading = "Recently Played";
            for (Song s : cachedAllSongs) {
                if (s.lastPlayedAt > 0) filtered.add(s);
            }
            filtered.sort((a, b) -> Long.compare(b.lastPlayedAt, a.lastPlayedAt));
        } else if (checkedId == R.id.chip_cat_most_played) {
            heading = "Top Played";
            for (Song s : cachedAllSongs) {
                if (s.playCount > 0) filtered.add(s);
            }
            filtered.sort((a, b) -> Integer.compare(b.playCount, a.playCount));
        } else if (checkedId == R.id.chip_cat_short) {
            heading = "Under 3 Minutes";
            for (Song s : cachedAllSongs) {
                if (s.duration > 0 && s.duration < 180_000L) filtered.add(s);
            }
        } else if (checkedId == R.id.chip_cat_long) {
            heading = "4+ Minutes";
            for (Song s : cachedAllSongs) {
                if (s.duration >= 240_000L) filtered.add(s);
            }
        } else {
            filtered.addAll(cachedAllSongs);
        }

        if (checkedId != R.id.chip_cat_recent && checkedId != R.id.chip_cat_most_played) {
            filtered = MusicRepository.sortSongs(filtered, viewModel.getSongSortOrder());
        }

        headerBinding.txtHomeSongsHeading.setText(heading + " (" + filtered.size() + ")");
        songAdapter.submitList(filtered);
        boolean empty = filtered.isEmpty();
        headerBinding.homeEmptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            headerBinding.txtHomeEmptyMessage.setText(cachedAllSongs.isEmpty()
                    ? "No local audio files loaded yet. Grant storage permission or scan your device."
                    : "No tracks match the selected category.");
        }
    }

    private void showEditProfileDialog() {
        final EditText input = new EditText(requireContext());
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        input.setText(viewModel.getPreferenceManager().getProfileName());
        input.setSelection(input.getText().length());
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Your Display Name")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    viewModel.getPreferenceManager().setProfileName(input.getText().toString());
                    if (binding != null) {
                        binding.txtProfileName.setText(viewModel.getPreferenceManager().getProfileName());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showNotificationCenterDialog() {
        long lastScan = viewModel.getPreferenceManager().getLastScanTime();
        String scanText = lastScan > 0
                ? DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(lastScan))
                : "Not scanned yet";
        Long timerMs = SleepTimerManager.getInstance().getRemainingMs().getValue();
        Boolean endTrack = SleepTimerManager.getInstance().getStopAtEndOfTrack().getValue();
        String timerStatus = (endTrack != null && endTrack)
                ? "Active (End of track)"
                : (timerMs != null && timerMs > 0
                ? "Active (" + TimeUtils.formatCountdown(timerMs) + ")"
                : "Off");

        String summary = "Library Tracks: " + cachedAllSongs.size()
                + "\nLast Scan: " + scanText
                + "\nSleep Timer: " + timerStatus;

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Library & Playback Status")
                .setMessage(summary)
                .setPositiveButton("Rescan Library", (d, w) -> {
                    if (getActivity() instanceof PlaybackHost) {
                        ((PlaybackHost) getActivity()).requestRescanLibrary();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (binding != null) {
            binding.homeRecyclerView.setAdapter(null);
        }
        headerBinding = null;
        binding = null;
    }

    private static final class SingleHeaderAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final View headerView;

        SingleHeaderAdapter(View headerView) {
            this.headerView = headerView;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (headerView.getParent() instanceof ViewGroup) {
                ((ViewGroup) headerView.getParent()).removeView(headerView);
            }
            return new RecyclerView.ViewHolder(headerView) {};
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        }

        @Override
        public int getItemCount() {
            return 1;
        }
    }
}
