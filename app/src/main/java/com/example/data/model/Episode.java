package com.example.data.model;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;
import java.util.Objects;

/**
 * Entité Room représentant un épisode de podcast audio-visuel dans la table "episodes".
 */
@Entity(tableName = "episodes")
public class Episode {

    @PrimaryKey
    public final long id;

    @NonNull
    public final String title;

    @NonNull
    public final String description;

    @NonNull
    public final String category; // "NASA", "Psychologie", "Sciences", "Philosophie", "Culture générale"

    public final int duration; // durée en secondes

    @NonNull
    public final String audio_path; // identifiant de ressource raw

    @NonNull
    public final String cover_path; // identifiant de ressource drawable

    @NonNull
    public final String source;

    @NonNull
    public final String level; // "Découverte", "Intermédiaire", "Avancé"

    public final int durationMinutes;

    @NonNull
    public final String tags;

    /**
     * Constructeur complet utilisé par Room et le jeu de données initial.
     */
    public Episode(
            long id,
            @NonNull String title,
            @NonNull String description,
            @NonNull String category,
            int duration,
            @NonNull String audio_path,
            @NonNull String cover_path,
            @NonNull String source,
            @NonNull String level,
            int durationMinutes,
            @NonNull String tags
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.category = category;
        this.duration = duration;
        this.audio_path = audio_path;
        this.cover_path = cover_path;
        this.source = source;
        this.level = level;
        this.durationMinutes = durationMinutes;
        this.tags = tags;
    }

    /**
     * Constructeur simplifié avec valeurs par défaut (source, niveau, durée calculée en minutes).
     */
    @Ignore
    public Episode(
            long id,
            @NonNull String title,
            @NonNull String description,
            @NonNull String category,
            int duration,
            @NonNull String audio_path,
            @NonNull String cover_path,
            @NonNull String level,
            int durationMinutes,
            @NonNull String tags
    ) {
        this(id, title, description, category, duration, audio_path, cover_path,
                "DISCOVER Originals", level, durationMinutes, tags);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Episode)) return false;
        Episode episode = (Episode) o;
        return id == episode.id
                && duration == episode.duration
                && durationMinutes == episode.durationMinutes
                && title.equals(episode.title)
                && description.equals(episode.description)
                && category.equals(episode.category)
                && audio_path.equals(episode.audio_path)
                && cover_path.equals(episode.cover_path)
                && source.equals(episode.source)
                && level.equals(episode.level)
                && tags.equals(episode.tags);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, description, category, duration, audio_path,
                cover_path, source, level, durationMinutes, tags);
    }
}
