package com.example.mymusic.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.mymusic.R;
import com.example.mymusic.databinding.ItemPlaylistBinding;
import com.example.mymusic.models.PlaylistWithDetails;

import java.util.Objects;

/**
 * Adapter displaying playlists with cover art, song counts, and context menu actions.
 */
public class PlaylistAdapter extends ListAdapter<PlaylistWithDetails, PlaylistAdapter.ViewHolder> {

    public interface OnPlaylistClickListener {
        void onPlaylistClick(PlaylistWithDetails playlist);
        void onPlaylistOptionsClick(PlaylistWithDetails playlist, View anchor);
    }

    private static final DiffUtil.ItemCallback<PlaylistWithDetails> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<PlaylistWithDetails>() {
                @Override
                public boolean areItemsTheSame(@NonNull PlaylistWithDetails oldItem, @NonNull PlaylistWithDetails newItem) {
                    return oldItem.id == newItem.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull PlaylistWithDetails oldItem, @NonNull PlaylistWithDetails newItem) {
                    return oldItem.id == newItem.id
                            && oldItem.songCount == newItem.songCount
                            && oldItem.sortOrder == newItem.sortOrder
                            && Objects.equals(oldItem.name, newItem.name)
                            && Objects.equals(oldItem.getDisplayArtworkUri(), newItem.getDisplayArtworkUri());
                }
            };

    private OnPlaylistClickListener listener;

    public PlaylistAdapter() {
        super(DIFF_CALLBACK);
    }

    public void setOnPlaylistClickListener(OnPlaylistClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPlaylistBinding binding = ItemPlaylistBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemPlaylistBinding binding;

        ViewHolder(ItemPlaylistBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            binding.getRoot().setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onPlaylistClick(getItem(pos));
                }
            });
            binding.btnPlaylistMore.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onPlaylistOptionsClick(getItem(pos), v);
                }
            });
        }

        void bind(PlaylistWithDetails item) {
            binding.playlistName.setText(item.name);
            binding.playlistCount.setText(item.songCount == 1 ? "1 track" : item.songCount + " tracks");
            String art = item.getDisplayArtworkUri();
            if (art != null && !art.isEmpty()) {
                Glide.with(binding.playlistArt)
                        .load(art)
                        .override(160, 160)
                        .dontAnimate()
                        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                        .placeholder(R.drawable.ic_library)
                        .error(R.drawable.ic_library)
                        .into(binding.playlistArt);
            } else {
                Glide.with(binding.playlistArt).clear(binding.playlistArt);
                binding.playlistArt.setImageResource(R.drawable.ic_library);
            }
        }
    }
}
