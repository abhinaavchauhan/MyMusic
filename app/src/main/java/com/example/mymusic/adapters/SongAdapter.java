package com.example.mymusic.adapters;

import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.mymusic.R;
import com.example.mymusic.databinding.ItemSongBinding;
import com.example.mymusic.models.Song;
import com.example.mymusic.utils.TimeUtils;

/**
 * DiffUtil-powered RecyclerView adapter for song lists with active-track highlighting,
 * favorite toggling, and track options callbacks.
 */
public class SongAdapter extends ListAdapter<Song, SongAdapter.SongViewHolder> {

    public interface OnItemClickListener {
        void onItemClick(Song song);
    }

    public interface OnOptionsClickListener {
        void onOptionsClick(Song song, android.view.View anchor);
    }

    public interface OnFavoriteClickListener {
        void onFavoriteClick(Song song);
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

    private OnItemClickListener listener;
    private OnOptionsClickListener optionsListener;
    private OnFavoriteClickListener favoriteListener;
    private long activeSongId = -1L;

    private boolean colorsInitialized = false;
    private int colorPrimary;
    private int colorOnSurface;
    private ColorStateList secondaryTint;
    private ColorStateList favoriteTint;

    public SongAdapter() {
        super(DIFF_CALLBACK);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void setOnOptionsClickListener(OnOptionsClickListener optionsListener) {
        this.optionsListener = optionsListener;
    }

    public void setOnFavoriteClickListener(OnFavoriteClickListener favoriteListener) {
        this.favoriteListener = favoriteListener;
    }

    public void setActiveSongId(long songId) {
        if (this.activeSongId == songId) return;
        long previous = this.activeSongId;
        this.activeSongId = songId;
        for (int i = 0; i < getCurrentList().size(); i++) {
            long id = getCurrentList().get(i).id;
            if (id == previous || id == songId) {
                notifyItemChanged(i);
            }
        }
    }

    @NonNull
    @Override
    public SongViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (!colorsInitialized) {
            android.content.Context ctx = parent.getContext();
            TypedValue tv = new TypedValue();
            ctx.getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true);
            colorPrimary = tv.data;
            ctx.getTheme().resolveAttribute(com.google.android.material.R.attr.colorOnSurface, tv, true);
            colorOnSurface = tv.data;
            ctx.getTheme().resolveAttribute(android.R.attr.textColorSecondary, tv, true);
            secondaryTint = ColorStateList.valueOf(tv.data);
            favoriteTint = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.neon_pink));
            colorsInitialized = true;
        }
        ItemSongBinding binding = ItemSongBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new SongViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull SongViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    class SongViewHolder extends RecyclerView.ViewHolder {
        private final ItemSongBinding binding;

        SongViewHolder(ItemSongBinding binding) {
            super(binding.getRoot());
            this.binding = binding;

            binding.getRoot().setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onItemClick(getItem(pos));
                }
            });

            binding.btnOptions.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (optionsListener != null && pos != RecyclerView.NO_POSITION) {
                    optionsListener.onOptionsClick(getItem(pos), v);
                }
            });

            binding.btnFavoriteItem.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (favoriteListener != null && pos != RecyclerView.NO_POSITION) {
                    favoriteListener.onFavoriteClick(getItem(pos));
                }
            });
        }

        void bind(Song song) {
            binding.songTitle.setText(song.title);
            binding.songArtist.setText(song.artist);
            binding.songDuration.setText(TimeUtils.formatDuration(song.duration));

            boolean isCurrent = song.id == activeSongId;
            binding.songTitle.setTextColor(isCurrent ? colorPrimary : colorOnSurface);

            if (song.isFavorite) {
                binding.btnFavoriteItem.setImageResource(R.drawable.ic_favorite_filled);
                binding.btnFavoriteItem.setImageTintList(favoriteTint);
            } else {
                binding.btnFavoriteItem.setImageResource(R.drawable.ic_favorite_border);
                binding.btnFavoriteItem.setImageTintList(secondaryTint);
            }

            if (song.artworkUri != null && !song.artworkUri.isEmpty()) {
                Glide.with(binding.songAlbumArt)
                        .load(song.artworkUri)
                        .override(160, 160)
                        .dontAnimate()
                        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                        .placeholder(R.drawable.ic_music_note)
                        .error(R.drawable.ic_music_note)
                        .into(binding.songAlbumArt);
            } else {
                Glide.with(binding.songAlbumArt).clear(binding.songAlbumArt);
                binding.songAlbumArt.setImageResource(R.drawable.ic_music_note);
            }
        }
    }
}
