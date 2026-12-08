package com.example.mymusic.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.mymusic.R;
import com.example.mymusic.adapters.CollectionAdapter;
import com.example.mymusic.adapters.SearchHistoryAdapter;
import com.example.mymusic.adapters.SongAdapter;
import com.example.mymusic.databinding.FragmentSearchBinding;
import com.example.mymusic.models.AlbumItem;
import com.example.mymusic.models.ArtistItem;
import com.example.mymusic.models.Song;
import com.example.mymusic.repositories.MusicRepository;
import com.example.mymusic.utils.PlaybackHost;
import com.example.mymusic.utils.SongActionsHelper;
import com.example.mymusic.viewmodels.SharedMusicViewModel;
import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Real-time debounced offline search across song titles, artists, and albums with search history and suggestions.
 */
public class SearchFragment extends Fragment {

    private FragmentSearchBinding binding;
    private SharedMusicViewModel viewModel;
    private SongAdapter songAdapter;
    private CollectionAdapter collectionAdapter;
    private SearchHistoryAdapter historyAdapter;

    private final Handler debounceHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearchRunnable;
    private List<Song> latestSongResults = new ArrayList<>();
    private List<Song> allLibrarySongs = new ArrayList<>();
    private String currentQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSearchBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(SharedMusicViewModel.class);

        setupAdapters();
        setupSearchInput();
        observeViewModel();
    }

    private void setupAdapters() {
        songAdapter = new SongAdapter();
        songAdapter.setOnItemClickListener(song -> {
            if (!currentQuery.isEmpty()) {
                viewModel.saveSearchQuery(currentQuery);
            }
            List<Song> list = songAdapter.getCurrentList();
            int idx = list.indexOf(song);
            viewModel.playQueue(list, Math.max(0, idx), false);
        });
        songAdapter.setOnFavoriteClickListener(song -> viewModel.toggleFavorite(song));
        songAdapter.setOnOptionsClickListener((song, anchor) ->
                SongActionsHelper.showSongOptionsMenu(
                        requireContext(), anchor, song, viewModel,
                        getActivity() instanceof PlaybackHost ? (PlaybackHost) getActivity() : null,
                        null));

        collectionAdapter = new CollectionAdapter();
        collectionAdapter.setOnEntryClickListener(entry -> {
            if (!currentQuery.isEmpty()) {
                viewModel.saveSearchQuery(currentQuery);
            }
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
            }
        });

        historyAdapter = new SearchHistoryAdapter();
        historyAdapter.setOnHistoryActionListener(new SearchHistoryAdapter.OnHistoryActionListener() {
            @Override
            public void onHistorySelected(String query) {
                binding.editSearchQuery.setText(query);
                binding.editSearchQuery.setSelection(query.length());
            }

            @Override
            public void onHistoryDeleted(String query) {
                viewModel.deleteSearchQuery(query);
            }
        });

        binding.recyclerSearchHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerSearchHistory.setAdapter(historyAdapter);

        binding.recyclerSearchResults.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerSearchResults.setAdapter(songAdapter);

        binding.btnSearchBack.setOnClickListener(v -> {
            if (getActivity() instanceof PlaybackHost) {
                ((PlaybackHost) getActivity()).navigateBack();
            }
        });
        binding.btnClearSearchHistory.setOnClickListener(v -> viewModel.clearSearchHistory());
        binding.searchFilterChips.setOnCheckedStateChangeListener((group, checkedIds) -> renderResults());
    }

    private void setupSearchInput() {
        binding.editSearchQuery.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s != null ? s.toString().trim() : "";
                currentQuery = q;
                if (pendingSearchRunnable != null) {
                    debounceHandler.removeCallbacks(pendingSearchRunnable);
                }
                if (q.isEmpty()) {
                    binding.searchLoading.setVisibility(View.GONE);
                    viewModel.setSearchQuery("");
                    renderIdleState();
                } else {
                    binding.searchIdleContainer.setVisibility(View.GONE);
                    binding.txtSearchEmpty.setVisibility(View.GONE);
                    binding.searchLoading.setVisibility(View.VISIBLE);
                    pendingSearchRunnable = () -> viewModel.setSearchQuery(q);
                    debounceHandler.postDelayed(pendingSearchRunnable, 250);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.editSearchQuery.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH && !currentQuery.isEmpty()) {
                viewModel.saveSearchQuery(currentQuery);
                return true;
            }
            return false;
        });
    }

    private void observeViewModel() {
        viewModel.getAllLocalSongs().observe(getViewLifecycleOwner(), songs -> {
            allLibrarySongs = songs != null ? songs : new ArrayList<>();
            buildSuggestions(allLibrarySongs);
            if (!currentQuery.isEmpty()) {
                renderResults();
            }
        });

        viewModel.getSearchResults().observe(getViewLifecycleOwner(), songs -> {
            latestSongResults = songs != null ? songs : new ArrayList<>();
            if (!currentQuery.isEmpty()) {
                renderResults();
            }
        });

        viewModel.getRecentSearches().observe(getViewLifecycleOwner(), history -> {
            boolean hasHistory = history != null && !history.isEmpty();
            historyAdapter.submitList(history);
            binding.historyHeader.setVisibility(hasHistory ? View.VISIBLE : View.GONE);
            binding.recyclerSearchHistory.setVisibility(hasHistory ? View.VISIBLE : View.GONE);
            binding.txtEmptyHistory.setVisibility(hasHistory ? View.GONE : View.VISIBLE);
        });

        viewModel.getCurrentPlayingSong().observe(getViewLifecycleOwner(), song ->
                songAdapter.setActiveSongId(song != null ? song.id : -1L));
    }

    private void buildSuggestions(List<Song> songs) {
        if (binding == null) return;
        binding.chipGroupSuggestions.removeAllViews();
        List<ArtistItem> artists = MusicRepository.groupArtists(songs);
        int limit = Math.min(8, artists.size());
        binding.txtSuggestionsLabel.setVisibility(limit > 0 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < limit; i++) {
            String name = artists.get(i).artistName;
            Chip chip = new Chip(requireContext());
            chip.setText(name);
            chip.setOnClickListener(v -> {
                binding.editSearchQuery.setText(name);
                binding.editSearchQuery.setSelection(name.length());
            });
            binding.chipGroupSuggestions.addView(chip);
        }
    }

    private void renderIdleState() {
        binding.searchIdleContainer.setVisibility(View.VISIBLE);
        binding.recyclerSearchResults.setVisibility(View.GONE);
        binding.txtSearchEmpty.setVisibility(View.GONE);
    }

    private void renderResults() {
        if (binding == null || currentQuery.isEmpty()) return;
        binding.searchLoading.setVisibility(View.GONE);
        binding.searchIdleContainer.setVisibility(View.GONE);

        int filterId = binding.searchFilterChips.getCheckedChipId();
        String lower = currentQuery.toLowerCase(Locale.US);

        if (filterId == R.id.chip_search_artists) {
            List<ArtistItem> artists = MusicRepository.groupArtists(allLibrarySongs);
            List<CollectionAdapter.Entry> matches = new ArrayList<>();
            for (ArtistItem ar : artists) {
                if (ar.artistName.toLowerCase(Locale.US).contains(lower)) {
                    matches.add(new CollectionAdapter.Entry(
                            "s_art_" + ar.artistName,
                            ar.artistName,
                            ar.albumCount + " albums · " + ar.songCount + " tracks",
                            ar.artworkUri,
                            ar.songCount,
                            R.drawable.ic_person,
                            ar
                    ));
                }
            }
            binding.recyclerSearchResults.setAdapter(collectionAdapter);
            collectionAdapter.submitList(matches);
            showEmptyOrResults(matches.isEmpty());
        } else if (filterId == R.id.chip_search_albums) {
            List<AlbumItem> albums = MusicRepository.groupAlbums(allLibrarySongs);
            List<CollectionAdapter.Entry> matches = new ArrayList<>();
            for (AlbumItem al : albums) {
                if (al.albumName.toLowerCase(Locale.US).contains(lower)
                        || al.artistName.toLowerCase(Locale.US).contains(lower)) {
                    matches.add(new CollectionAdapter.Entry(
                            "s_alb_" + al.albumId,
                            al.albumName,
                            al.artistName,
                            al.artworkUri,
                            al.songCount,
                            R.drawable.ic_album,
                            al
                    ));
                }
            }
            binding.recyclerSearchResults.setAdapter(collectionAdapter);
            collectionAdapter.submitList(matches);
            showEmptyOrResults(matches.isEmpty());
        } else {
            List<Song> filteredSongs = latestSongResults;
            if (filterId == R.id.chip_search_songs) {
                filteredSongs = new ArrayList<>();
                for (Song s : latestSongResults) {
                    if (s.title != null && s.title.toLowerCase(Locale.US).contains(lower)) {
                        filteredSongs.add(s);
                    }
                }
            }
            binding.recyclerSearchResults.setAdapter(songAdapter);
            songAdapter.submitList(filteredSongs);
            showEmptyOrResults(filteredSongs.isEmpty());
        }
    }

    private void showEmptyOrResults(boolean empty) {
        binding.txtSearchEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.recyclerSearchResults.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (pendingSearchRunnable != null) {
            debounceHandler.removeCallbacks(pendingSearchRunnable);
        }
        binding = null;
    }
}
