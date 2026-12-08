package com.example.mymusic.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.MediaItem;
import androidx.media3.session.MediaController;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mymusic.adapters.QueueAdapter;
import com.example.mymusic.databinding.SheetQueueBinding;
import com.example.mymusic.utils.MediaItemMapper;
import com.example.mymusic.utils.PlaybackHost;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;
import java.util.List;

/**
 * Bottom sheet displaying the live ExoPlayer queue with jump-to-track, drag reorder, and removal.
 */
public class QueueBottomSheet extends BottomSheetDialogFragment {

    private SheetQueueBinding binding;
    private QueueAdapter adapter;
    private ItemTouchHelper itemTouchHelper;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetQueueBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adapter = new QueueAdapter();
        binding.recyclerQueue.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerQueue.setAdapter(adapter);

        ItemTouchHelper.SimpleCallback dragCallback = new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                int from = viewHolder.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false;
                MediaController controller = getController();
                if (controller != null) {
                    controller.moveMediaItem(from, to);
                }
                adapter.onItemMoved(from, to);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
            }
        };
        itemTouchHelper = new ItemTouchHelper(dragCallback);
        itemTouchHelper.attachToRecyclerView(binding.recyclerQueue);

        adapter.setListener(new QueueAdapter.QueueActionListener() {
            @Override
            public void onQueueItemClick(int position) {
                MediaController controller = getController();
                if (controller != null && position >= 0 && position < controller.getMediaItemCount()) {
                    controller.seekToDefaultPosition(position);
                    controller.play();
                    refreshQueue();
                }
            }

            @Override
            public void onQueueItemRemoved(int position) {
                MediaController controller = getController();
                if (controller != null && position >= 0 && position < controller.getMediaItemCount()) {
                    controller.removeMediaItem(position);
                    adapter.removeAt(position);
                    updateEmptyAndSubtitle();
                }
            }

            @Override
            public void onStartDrag(RecyclerView.ViewHolder holder) {
                itemTouchHelper.startDrag(holder);
            }
        });

        binding.btnShuffleQueue.setOnClickListener(v -> {
            MediaController controller = getController();
            if (controller != null) {
                controller.setShuffleModeEnabled(!controller.getShuffleModeEnabled());
                refreshQueue();
            }
        });

        refreshQueue();
    }

    @Nullable
    private MediaController getController() {
        if (getActivity() instanceof PlaybackHost) {
            return ((PlaybackHost) getActivity()).getPlaybackController();
        }
        return null;
    }

    private void refreshQueue() {
        MediaController controller = getController();
        List<QueueAdapter.QueueItem> items = new ArrayList<>();
        int currentIndex = -1;
        if (controller != null) {
            int count = controller.getMediaItemCount();
            currentIndex = controller.getCurrentMediaItemIndex();
            for (int i = 0; i < count; i++) {
                MediaItem item = controller.getMediaItemAt(i);
                long id = MediaItemMapper.extractSongId(item);
                String title = item.mediaMetadata.title != null ? item.mediaMetadata.title.toString() : "Track";
                String artist = item.mediaMetadata.artist != null ? item.mediaMetadata.artist.toString() : "Unknown Artist";
                String art = item.mediaMetadata.artworkUri != null ? item.mediaMetadata.artworkUri.toString() : null;
                items.add(new QueueAdapter.QueueItem(id, title, artist, art));
            }
            binding.btnShuffleQueue.setAlpha(controller.getShuffleModeEnabled() ? 1.0f : 0.6f);
        }
        adapter.submitQueue(items, currentIndex);
        updateEmptyAndSubtitle();
        if (currentIndex >= 0 && currentIndex < items.size()) {
            binding.recyclerQueue.scrollToPosition(currentIndex);
        }
    }

    private void updateEmptyAndSubtitle() {
        if (binding == null) return;
        int count = adapter.getItemCount();
        binding.txtQueueSubtitle.setText(count == 1 ? "1 track" : count + " tracks");
        binding.txtEmptyQueue.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
        binding.recyclerQueue.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
