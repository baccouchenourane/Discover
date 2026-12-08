package com.example.data.model;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Entité Room conservant l'historique des épisodes récemment écoutés.
 */
@Entity(
        tableName = "listening_history",
        foreignKeys = @ForeignKey(
                entity = Episode.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE
        ),
        indices = @Index(value = {"episode_id"})
)
public class ListeningHistory {

    @PrimaryKey(autoGenerate = true)
    public final long id;

    @ColumnInfo(name = "episode_id")
    public final long episodeId;

    @ColumnInfo(name = "last_played_at")
    public final long lastPlayedAt;

    /**
     * Constructeur complet utilisé par Room.
     */
    public ListeningHistory(long id, long episodeId, long lastPlayedAt) {
        this.id = id;
        this.episodeId = episodeId;
        this.lastPlayedAt = lastPlayedAt;
    }

    /**
     * Constructeur utilisé lors d'une nouvelle écoute.
     */
    @Ignore
    public ListeningHistory(long episodeId, long lastPlayedAt) {
        this(0L, episodeId, lastPlayedAt);
    }
}
