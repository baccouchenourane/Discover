package com.example.data.model;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

/**
 * Entité Room persistante représentant le profil affiché et les thèmes favoris de l'utilisateur.
 */
@Entity(tableName = "user_profile")
public class UserProfile {

    @PrimaryKey
    public final long id;

    @NonNull
    @ColumnInfo(name = "display_name")
    public final String displayName;

    @NonNull
    @ColumnInfo(name = "preferred_topics")
    public final String preferredTopics;

    /**
     * Constructeur complet utilisé par Room.
     */
    public UserProfile(long id, @NonNull String displayName, @NonNull String preferredTopics) {
        this.id = id;
        this.displayName = displayName;
        this.preferredTopics = preferredTopics;
    }

    /**
     * Constructeur simplifié ciblant l'enregistrement unique d'identifiant 1.
     */
    @Ignore
    public UserProfile(@NonNull String displayName, @NonNull String preferredTopics) {
        this(1L, displayName, preferredTopics);
    }
}
