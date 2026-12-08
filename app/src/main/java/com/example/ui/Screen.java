package com.example.ui;

import androidx.annotation.Nullable;

/**
 * Représente les destinations de navigation internes de l'application DISCOVER.
 */
public abstract class Screen {

    private Screen() {
        // Hiérarchie fermée
    }

    /**
     * Écran principal regroupant les 4 onglets du menu inférieur.
     */
    public static final class MainNav extends Screen {
        public static final MainNav INSTANCE = new MainNav();

        private MainNav() {
        }
    }

    /**
     * Fiche détaillée d'un épisode.
     */
    public static final class EpisodeDetail extends Screen {
        public final long episodeId;

        public EpisodeDetail(long episodeId) {
            this.episodeId = episodeId;
        }
    }

    /**
     * Lecteur audio-visuel immersif d'un épisode.
     */
    public static final class Player extends Screen {
        public final long episodeId;

        public Player(long episodeId) {
            this.episodeId = episodeId;
        }
    }

    /**
     * Galerie des ressources documentaires synchronisées d'un épisode.
     */
    public static final class Gallery extends Screen {
        public final long episodeId;
        @Nullable
        public final Long initialVisualId;

        public Gallery(long episodeId, @Nullable Long initialVisualId) {
            this.episodeId = episodeId;
            this.initialVisualId = initialVisualId;
        }
    }
}
