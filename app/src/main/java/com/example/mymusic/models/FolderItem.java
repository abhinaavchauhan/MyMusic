package com.example.mymusic.models;

/**
 * Aggregated Folder summary derived from local audio file paths.
 */
public class FolderItem {
    public final String folderPath;
    public final String folderName;
    public final int songCount;

    public FolderItem(String folderPath, String folderName, int songCount) {
        this.folderPath = folderPath;
        this.folderName = folderName;
        this.songCount = songCount;
    }
}
