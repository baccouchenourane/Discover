package com.example.data.model;

import androidx.annotation.NonNull;
import androidx.room.Embedded;
import androidx.room.Relation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Objet relationnel Room regroupant un épisode et l'ensemble de ses visuels synchronisés.
 */
public class EpisodeWithVisuals {

    @Embedded
    @NonNull
    public final Episode episode;

    @Relation(
            parentColumn = "id",
            entityColumn = "episode_id"
    )
    @NonNull
    public final List<VisualResource> visuals;

    public EpisodeWithVisuals(@NonNull Episode episode, @NonNull List<VisualResource> visuals) {
        this.episode = episode;
        this.visuals = visuals;
    }

    /**
     * Retourne une copie des visuels triée par horodatage croissant.
     */
    @NonNull
    public List<VisualResource> getSortedVisuals() {
        List<VisualResource> sorted = new ArrayList<>(visuals);
        Collections.sort(sorted, Comparator.comparingInt(v -> v.timestamp));
        return sorted;
    }
}
