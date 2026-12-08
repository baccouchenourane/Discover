package com.example.data.repository;

import androidx.annotation.NonNull;
import com.example.utils.RecommendedEpisodeScore;
import java.util.Collections;
import java.util.List;

/**
 * Représente le lot de recommandations IA mis en cache localement pour une durée de 24 heures.
 */
public final class CachedAiRecommendations {

    @NonNull
    public final String signature;
    public final long cachedAtMs;
    @NonNull
    public final String headline;
    @NonNull
    public final List<RecommendedEpisodeScore> ranked;

    public CachedAiRecommendations(
            @NonNull String signature,
            long cachedAtMs,
            @NonNull String headline,
            @NonNull List<RecommendedEpisodeScore> ranked
    ) {
        this.signature = signature;
        this.cachedAtMs = cachedAtMs;
        this.headline = headline;
        this.ranked = Collections.unmodifiableList(ranked);
    }
}
