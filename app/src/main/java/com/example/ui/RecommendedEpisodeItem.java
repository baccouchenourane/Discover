package com.example.ui;

import androidx.annotation.NonNull;
import com.example.data.model.Episode;

/**
 * Élément recommandé associant un épisode à sa justification et à son origine (IA ou repli local).
 */
public final class RecommendedEpisodeItem {

    @NonNull
    public final Episode episode;
    @NonNull
    public final String reason;
    public final boolean isAiGenerated;

    public RecommendedEpisodeItem(
            @NonNull Episode episode,
            @NonNull String reason,
            boolean isAiGenerated
    ) {
        this.episode = episode;
        this.reason = reason;
        this.isAiGenerated = isAiGenerated;
    }
}
