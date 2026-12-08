package com.example.data.model;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Entité Room enregistrant un épisode mis en favori par l'utilisateur.
 */
@Entity(
        tableName = "favorites",
        foreignKeys = @ForeignKey(
                entity = Episode.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE
        ),
        indices = @Index(value = {"episode_id"}, unique = true)
)
public class Favorite {

    @PrimaryKey(autoGenerate = true)
    public final long id;

    @ColumnInfo(name = "episode_id")
    public final long episode_id;

    /**
     * Constructeur complet utilisé par Room.
     */
    public Favorite(long id, long episode_id) {
        this.id = id;
        this.episode_id = episode_id;
    }

    /**
     * Constructeur pratique pour insérer un nouveau favori avec identifiant auto-généré.
     */
    @Ignore
    public Favorite(long episode_id) {
        this(0L, episode_id);
    }
}
