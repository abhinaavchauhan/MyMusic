package com.example.mymusic.adapters;

import android.annotation.SuppressLint;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.mymusic.R;
import com.example.mymusic.databinding.ItemQueueBinding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Playback queue adapter supporting drag-and-drop reordering and item removal.
 */
public class QueueAdapter extends RecyclerView.Adapter<QueueAdapter.ViewHolder> {

    public static final class QueueItem {
        public final long songId;
        public final String title;
        public final String artist;
        public final String artworkUri;

        public QueueItem(long songId, String title, String artist, String artworkUri) {
            this.songId = songId;
            this.title = title;
            this.artist = artist;
            this.artworkUri = artworkUri;
        }
    }

    public interface QueueActionListener {
        void onQueueItemClick(int position);
        void onQueueItemRemoved(int position);
        void onStartDrag(RecyclerView.ViewHolder holder);
    }

    private final List<QueueItem> items = new ArrayList<>();
    private int currentPlayingIndex = -1;
    private QueueActionListener listener;

    public void setListener(QueueActionListener listener) {
        this.listener = listener;
    }

    public void submitQueue(List<QueueItem> newItems, int playingIndex) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        currentPlayingIndex = playingIndex;
        notifyDataSetChanged();
    }

    public void onItemMoved(int fromPos, int toPos) {
        if (fromPos < 0 || toPos < 0 || fromPos >= items.size() || toPos >= items.size()) return;
        Collections.swap(items, fromPos, toPos);
        if (currentPlayingIndex == fromPos) {
            currentPlayingIndex = toPos;
        } else if (fromPos < currentPlayingIndex && toPos >= currentPlayingIndex) {
            currentPlayingIndex--;
        } else if (fromPos > currentPlayingIndex && toPos <= currentPlayingIndex) {
            currentPlayingIndex++;
        }
        notifyItemMoved(fromPos, toPos);
    }

    public void removeAt(int pos) {
        if (pos < 0 || pos >= items.size()) return;
        items.remove(pos);
        if (pos < currentPlayingIndex) {
            currentPlayingIndex--;
        } else if (pos == currentPlayingIndex) {
            currentPlayingIndex = Math.min(currentPlayingIndex, items.size() - 1);
        }
        notifyItemRemoved(pos);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemQueueBinding binding = ItemQueueBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), position == currentPlayingIndex);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemQueueBinding binding;

        @SuppressLint("ClickableViewAccessibility")
        ViewHolder(ItemQueueBinding binding) {
            super(binding.getRoot());
            this.binding = binding;

            binding.getRoot().setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onQueueItemClick(pos);
                }
            });

            binding.btnQueueRemove.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onQueueItemRemoved(pos);
                }
            });

            binding.queueDragHandle.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN && listener != null) {
                    listener.onStartDrag(this);
                }
                return false;
            });
        }

        void bind(QueueItem item, boolean isCurrent) {
            binding.queueTitle.setText(item.title);
            binding.queueArtist.setText(item.artist);

            TypedValue tvPrimary = new TypedValue();
            TypedValue tvOnSurface = new TypedValue();
            binding.getRoot().getContext().getTheme().resolveAttribute(
                    androidx.appcompat.R.attr.colorPrimary, tvPrimary, true);
            binding.getRoot().getContext().getTheme().resolveAttribute(
                    com.google.android.material.R.attr.colorOnSurface, tvOnSurface, true);
            binding.queueTitle.setTextColor(isCurrent ? tvPrimary.data : tvOnSurface.data);

            if (item.artworkUri != null && !item.artworkUri.isEmpty()) {
                Glide.with(binding.queueArt)
                        .load(item.artworkUri)
                        .override(160, 160)
                        .dontAnimate()
                        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                        .placeholder(R.drawable.ic_music_note)
                        .error(R.drawable.ic_music_note)
                        .into(binding.queueArt);
            } else {
                Glide.with(binding.queueArt).clear(binding.queueArt);
                binding.queueArt.setImageResource(R.drawable.ic_music_note);
            }
        }
    }
}
