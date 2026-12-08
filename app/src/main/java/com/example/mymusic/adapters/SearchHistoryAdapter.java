package com.example.mymusic.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mymusic.databinding.ItemSearchHistoryBinding;
import com.example.mymusic.models.SearchHistoryItem;

/**
 * Adapter for recent search query history items.
 */
public class SearchHistoryAdapter extends ListAdapter<SearchHistoryItem, SearchHistoryAdapter.ViewHolder> {

    public interface OnHistoryActionListener {
        void onHistorySelected(String query);
        void onHistoryDeleted(String query);
    }

    private static final DiffUtil.ItemCallback<SearchHistoryItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<SearchHistoryItem>() {
                @Override
                public boolean areItemsTheSame(@NonNull SearchHistoryItem oldItem, @NonNull SearchHistoryItem newItem) {
                    return oldItem.query.equals(newItem.query);
                }

                @Override
                public boolean areContentsTheSame(@NonNull SearchHistoryItem oldItem, @NonNull SearchHistoryItem newItem) {
                    return oldItem.timestamp == newItem.timestamp && oldItem.query.equals(newItem.query);
                }
            };

    private OnHistoryActionListener listener;

    public SearchHistoryAdapter() {
        super(DIFF_CALLBACK);
    }

    public void setOnHistoryActionListener(OnHistoryActionListener listener) {
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSearchHistoryBinding binding = ItemSearchHistoryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemSearchHistoryBinding binding;

        ViewHolder(ItemSearchHistoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            binding.getRoot().setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onHistorySelected(getItem(pos).query);
                }
            });
            binding.btnDeleteHistory.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onHistoryDeleted(getItem(pos).query);
                }
            });
        }

        void bind(SearchHistoryItem item) {
            binding.txtHistoryQuery.setText(item.query);
        }
    }
}
