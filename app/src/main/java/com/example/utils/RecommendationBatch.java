package com.example.utils;

import androidx.annotation.NonNull;
import java.util.Collections;
import java.util.List;

/**
 * Lot complet retourné par le moteur de recommandation Gemini (accroche + classement).
 */
public final class RecommendationBatch {

    @NonNull
    public final String headline;
    @NonNull
    public final List<RecommendedEpisodeScore> ranked;

    public RecommendationBatch(
            @NonNull String headline,
            @NonNull List<RecommendedEpisodeScore> ranked
    ) {
        this.headline = headline;
        this.ranked = Collections.unmodifiableList(ranked);
    }
}
