package com.example.mymusic.database;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.mymusic.models.SearchHistoryItem;

import java.util.List;

/**
 * Data Access Object for persisted search history.
 */
@Dao
public interface SearchHistoryDao {

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 15")
    LiveData<List<SearchHistoryItem>> getRecentSearches();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(SearchHistoryItem item);

    @Query("DELETE FROM search_history WHERE query = :query")
    void deleteByQuery(String query);

    @Query("DELETE FROM search_history")
    void clearAll();
}
