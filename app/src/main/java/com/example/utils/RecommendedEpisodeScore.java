package com.example.utils;

import androidx.annotation.NonNull;

/**
 * Représente un épisode classé par le moteur de recommandation IA avec sa justification.
 */
public final class RecommendedEpisodeScore {

    public final long episodeId;
    @NonNull
    public final String reason;

    public RecommendedEpisodeScore(long episodeId, @NonNull String reason) {
        this.episodeId = episodeId;
        this.reason = reason;
    }
}
