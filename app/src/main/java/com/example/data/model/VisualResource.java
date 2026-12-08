package com.example.data.model;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;
import java.util.Objects;

/**
 * Entité Room représentant un visuel documenté synchronisé avec un horodatage d'épisode.
 */
@Entity(
        tableName = "visual_resources",
        foreignKeys = @ForeignKey(
                entity = Episode.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE
        ),
        indices = @Index(value = {"episode_id"})
)
public class VisualResource {

    @PrimaryKey
    public final long id;

    @ColumnInfo(name = "episode_id")
    public final long episode_id;

    @NonNull
    public final String title;

    @NonNull
    public final String description;

    @NonNull
    public final String type; // "image", "illustration", "document"

    @NonNull
    public final String file_path; // nom de ressource drawable

    @NonNull
    public final String source;

    public final int timestamp; // seconde de déclenchement

    @NonNull
    public final String credit;

    @NonNull
    public final String license;

    @NonNull
    public final String sourceUrl;

    /**
     * Constructeur complet utilisé par Room et les jeux de données initiaux.
     */
    public VisualResource(
            long id,
            long episode_id,
            @NonNull String title,
            @NonNull String description,
            @NonNull String type,
            @NonNull String file_path,
            @NonNull String source,
            int timestamp,
            @NonNull String credit,
            @NonNull String license,
            @NonNull String sourceUrl
    ) {
        this.id = id;
        this.episode_id = episode_id;
        this.title = title;
        this.description = description;
        this.type = type;
        this.file_path = file_path;
        this.source = source;
        this.timestamp = timestamp;
        this.credit = credit;
        this.license = license;
        this.sourceUrl = sourceUrl;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof VisualResource)) return false;
        VisualResource that = (VisualResource) o;
        return id == that.id
                && episode_id == that.episode_id
                && timestamp == that.timestamp
                && title.equals(that.title)
                && description.equals(that.description)
                && type.equals(that.type)
                && file_path.equals(that.file_path)
                && source.equals(that.source)
                && credit.equals(that.credit)
                && license.equals(that.license)
                && sourceUrl.equals(that.sourceUrl);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, episode_id, title, description, type, file_path,
                source, timestamp, credit, license, sourceUrl);
    }
}
