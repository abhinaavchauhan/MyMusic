package com.example.mymusic.models;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Persisted search query history item.
 */
@Entity(
        tableName = "search_history",
        indices = {@Index(value = {"query"}, unique = true)}
)
public class SearchHistoryItem {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String query;

    public long timestamp;

    public SearchHistoryItem(@NonNull String query, long timestamp) {
        this.query = query;
        this.timestamp = timestamp;
    }
}
