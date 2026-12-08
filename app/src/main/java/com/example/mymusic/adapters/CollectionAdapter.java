package com.example.mymusic.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.mymusic.R;
import com.example.mymusic.databinding.ItemCollectionBinding;

import java.util.Objects;

/**
 * Reusable adapter for Album, Artist, and Folder collection items.
 */
public class CollectionAdapter extends ListAdapter<CollectionAdapter.Entry, CollectionAdapter.ViewHolder> {

    public static final class Entry {
        public final String key;
        public final String title;
        public final String subtitle;
        public final String artworkUri;
        public final int count;
        @DrawableRes
        public final int fallbackIcon;
        public final Object payload;

        public Entry(String key, String title, String subtitle, String artworkUri, int count,
                     @DrawableRes int fallbackIcon, Object payload) {
            this.key = key;
            this.title = title;
            this.subtitle = subtitle;
            this.artworkUri = artworkUri;
            this.count = count;
            this.fallbackIcon = fallbackIcon;
            this.payload = payload;
        }
    }

    public interface OnEntryClickListener {
        void onEntryClick(Entry entry);
    }

    private static final DiffUtil.ItemCallback<Entry> DIFF_CALLBACK = new DiffUtil.ItemCallback<Entry>() {
        @Override
        public boolean areItemsTheSame(@NonNull Entry oldItem, @NonNull Entry newItem) {
            return Objects.equals(oldItem.key, newItem.key);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Entry oldItem, @NonNull Entry newItem) {
            return oldItem.count == newItem.count
                    && Objects.equals(oldItem.title, newItem.title)
                    && Objects.equals(oldItem.subtitle, newItem.subtitle)
                    && Objects.equals(oldItem.artworkUri, newItem.artworkUri);
        }
    };

    private OnEntryClickListener listener;

    public CollectionAdapter() {
        super(DIFF_CALLBACK);
    }

    public void setOnEntryClickListener(OnEntryClickListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCollectionBinding binding = ItemCollectionBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemCollectionBinding binding;

        ViewHolder(ItemCollectionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            binding.getRoot().setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onEntryClick(getItem(pos));
                }
            });
        }

        void bind(Entry entry) {
            binding.collectionTitle.setText(entry.title);
            binding.collectionSubtitle.setText(entry.subtitle);
            binding.collectionBadge.setText(String.valueOf(entry.count));
            if (entry.artworkUri != null && !entry.artworkUri.isEmpty()) {
                Glide.with(binding.collectionArt)
                        .load(entry.artworkUri)
                        .override(160, 160)
                        .dontAnimate()
                        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                        .placeholder(entry.fallbackIcon)
                        .error(entry.fallbackIcon)
                        .into(binding.collectionArt);
            } else {
                Glide.with(binding.collectionArt).clear(binding.collectionArt);
                binding.collectionArt.setImageResource(entry.fallbackIcon);
            }
        }
    }
}
