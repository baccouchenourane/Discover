package com.example.data.model;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

/**
 * Entité Room sauvegardant la position de lecture (en secondes) d'un épisode.
 */
@Entity(
        tableName = "playback_progress",
        foreignKeys = @ForeignKey(
                entity = Episode.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE
        )
)
public class PlaybackProgress {

    @PrimaryKey
    @ColumnInfo(name = "episode_id")
    public final long episode_id;

    @ColumnInfo(name = "position_seconds")
    public final int position_seconds;

    public PlaybackProgress(long episode_id, int position_seconds) {
        this.episode_id = episode_id;
        this.position_seconds = position_seconds;
    }
}
