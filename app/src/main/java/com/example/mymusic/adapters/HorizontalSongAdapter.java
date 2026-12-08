package com.example.mymusic.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.mymusic.R;
import com.example.mymusic.databinding.ItemSongHorizontalBinding;
import com.example.mymusic.models.Song;

/**
 * Horizontal song card adapter for Home screen carousels.
 */
public class HorizontalSongAdapter extends ListAdapter<Song, HorizontalSongAdapter.ViewHolder> {

    public interface OnSongClickListener {
        void onSongClick(Song song, int position);
    }

    private static final DiffUtil.ItemCallback<Song> DIFF_CALLBACK = new DiffUtil.ItemCallback<Song>() {
        @Override
        public boolean areItemsTheSame(@NonNull Song oldItem, @NonNull Song newItem) {
            return oldItem.id == newItem.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull Song oldItem, @NonNull Song newItem) {
            return oldItem.equals(newItem);
        }
    };

    private OnSongClickListener listener;

    public HorizontalSongAdapter() {
        super(DIFF_CALLBACK);
    }

    public void setOnSongClickListener(OnSongClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSongHorizontalBinding binding = ItemSongHorizontalBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemSongHorizontalBinding binding;

        ViewHolder(ItemSongHorizontalBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            binding.getRoot().setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onSongClick(getItem(pos), pos);
                }
            });
        }

        void bind(Song song) {
            binding.horizSongTitle.setText(song.title);
            binding.horizSongSubtitle.setText(song.artist);
            if (song.artworkUri != null && !song.artworkUri.isEmpty()) {
                Glide.with(binding.horizSongArt)
                        .load(song.artworkUri)
                        .override(320, 320)
                        .dontAnimate()
                        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                        .placeholder(R.drawable.ic_music_note)
                        .error(R.drawable.ic_music_note)
                        .into(binding.horizSongArt);
            } else {
                Glide.with(binding.horizSongArt).clear(binding.horizSongArt);
                binding.horizSongArt.setImageResource(R.drawable.ic_music_note);
            }
        }
    }
}
