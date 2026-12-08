package com.example.mymusic.adapters;

import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mymusic.databinding.ItemLyricLineBinding;
import com.example.mymusic.utils.LyricsParser;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter rendering synced or plain lyric lines with active-line highlighting and tap-to-seek.
 */
public class LyricsAdapter extends RecyclerView.Adapter<LyricsAdapter.ViewHolder> {

    public interface OnLineClickListener {
        void onLineClick(LyricsParser.LyricLine line);
    }

    private final List<LyricsParser.LyricLine> lines = new ArrayList<>();
    private int activeLineIndex = -1;
    private OnLineClickListener listener;

    public void setOnLineClickListener(OnLineClickListener listener) {
        this.listener = listener;
    }

    public void submitLines(List<LyricsParser.LyricLine> newLines) {
        int oldSize = lines.size();
        lines.clear();
        if (oldSize > 0) {
            notifyItemRangeRemoved(0, oldSize);
        }
        if (newLines != null && !newLines.isEmpty()) {
            lines.addAll(newLines);
            notifyItemRangeInserted(0, lines.size());
        }
        activeLineIndex = -1;
    }

    public void setActiveLineIndex(int index) {
        if (index == activeLineIndex) return;
        int prev = activeLineIndex;
        activeLineIndex = index;
        if (prev >= 0 && prev < lines.size()) notifyItemChanged(prev);
        if (index >= 0 && index < lines.size()) notifyItemChanged(index);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemLyricLineBinding binding = ItemLyricLineBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(lines.get(position), position == activeLineIndex);
    }

    @Override
    public int getItemCount() {
        return lines.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemLyricLineBinding binding;

        ViewHolder(ItemLyricLineBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
            binding.getRoot().setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onLineClick(lines.get(pos));
                }
            });
        }

        void bind(LyricsParser.LyricLine line, boolean isActive) {
            binding.txtLyricLine.setText(line.text);
            if (isActive) {
                TypedValue tvPrimary = new TypedValue();
                binding.getRoot().getContext().getTheme().resolveAttribute(
                        androidx.appcompat.R.attr.colorPrimary, tvPrimary, true);
                binding.txtLyricLine.setTextColor(tvPrimary.data);
                binding.txtLyricLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
                binding.txtLyricLine.setTypeface(Typeface.DEFAULT_BOLD);
            } else {
                TypedValue tvSecondary = new TypedValue();
                binding.getRoot().getContext().getTheme().resolveAttribute(
                        android.R.attr.textColorSecondary, tvSecondary, true);
                binding.txtLyricLine.setTextColor(tvSecondary.data);
                binding.txtLyricLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                binding.txtLyricLine.setTypeface(Typeface.DEFAULT);
            }
        }
    }
}
