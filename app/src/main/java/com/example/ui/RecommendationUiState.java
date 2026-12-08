package com.example.ui;

import androidx.annotation.NonNull;
import java.util.Collections;
import java.util.List;

/**
 * État d'interface des recommandations intelligentes sur l'écran d'accueil.
 */
public abstract class RecommendationUiState {

    private RecommendationUiState() {
        // Hiérarchie fermée
    }

    /**
     * Calcul ou chargement des recommandations en cours.
     */
    public static final class Loading extends RecommendationUiState {
        public static final Loading INSTANCE = new Loading();

        private Loading() {
        }
    }

    /**
     * Recommandations générées par Gemini ou servies depuis le cache local valide (24 h).
     */
    public static final class Success extends RecommendationUiState {
        @NonNull
        public final String headline;
        @NonNull
        public final List<RecommendedEpisodeItem> items;

        public Success(@NonNull String headline, @NonNull List<RecommendedEpisodeItem> items) {
            this.headline = headline;
            this.items = Collections.unmodifiableList(items);
        }
    }

    /**
     * Échec réseau/IA accompagné d'un classement local déterministe de repli.
     */
    public static final class Error extends RecommendationUiState {
        @NonNull
        public final String message;
        @NonNull
        public final List<RecommendedEpisodeItem> fallbackItems;

        public Error(
                @NonNull String message,
                @NonNull List<RecommendedEpisodeItem> fallbackItems
        ) {
            this.message = message;
            this.fallbackItems = Collections.unmodifiableList(fallbackItems);
        }
    }
}
