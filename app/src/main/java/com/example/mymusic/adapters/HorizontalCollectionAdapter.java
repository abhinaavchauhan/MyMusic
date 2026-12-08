package com.example.mymusic.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.mymusic.databinding.ItemCollectionHorizontalBinding;

import java.util.Objects;

/**
 * Horizontal carousel adapter for Albums, Artists, and Playlists on the Home screen.
 */
public class HorizontalCollectionAdapter extends ListAdapter<CollectionAdapter.Entry, HorizontalCollectionAdapter.ViewHolder> {

    private static final DiffUtil.ItemCallback<CollectionAdapter.Entry> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<CollectionAdapter.Entry>() {
                @Override
                public boolean areItemsTheSame(@NonNull CollectionAdapter.Entry oldItem, @NonNull CollectionAdapter.Entry newItem) {
                    return Objects.equals(oldItem.key, newItem.key);
                }

                @Override
                public boolean areContentsTheSame(@NonNull CollectionAdapter.Entry oldItem, @NonNull CollectionAdapter.Entry newItem) {
                    return oldItem.count == newItem.count
                            && Objects.equals(oldItem.title, newItem.title)
                            && Objects.equals(oldItem.subtitle, newItem.subtitle)
                            && Objects.equals(oldItem.artworkUri, newItem.artworkUri);
                }
            };

    private CollectionAdapter.OnEntryClickListener listener;

    public HorizontalCollectionAdapter() {
        super(DIFF_CALLBACK);
    }

    public void setOnEntryClickListener(CollectionAdapter.OnEntryClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCollectionHorizontalBinding binding = ItemCollectionHorizontalBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemCollectionHorizontalBinding binding;

        ViewHolder(ItemCollectionHorizontalBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            binding.getRoot().setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onEntryClick(getItem(pos));
                }
            });
        }

        void bind(CollectionAdapter.Entry entry) {
            binding.horizCollTitle.setText(entry.title);
            binding.horizCollSubtitle.setText(entry.subtitle);
            if (entry.artworkUri != null && !entry.artworkUri.isEmpty()) {
                Glide.with(binding.horizCollArt)
                        .load(entry.artworkUri)
                        .override(320, 320)
                        .dontAnimate()
                        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                        .placeholder(entry.fallbackIcon)
                        .error(entry.fallbackIcon)
                        .into(binding.horizCollArt);
            } else {
                Glide.with(binding.horizCollArt).clear(binding.horizCollArt);
                binding.horizCollArt.setImageResource(entry.fallbackIcon);
            }
        }
    }
}
