package com.example.data.repository;

import androidx.annotation.NonNull;
import com.example.data.model.User;

/**
 * Représente l'état de la session d'authentification locale au démarrage et durant la navigation.
 */
public abstract class AuthSessionState {

    private AuthSessionState() {
        // Hiérarchie fermée
    }

    /**
     * Lecture initiale de la session en cours.
     */
    public static final class Loading extends AuthSessionState {
        public static final Loading INSTANCE = new Loading();

        private Loading() {
        }
    }

    /**
     * Aucun utilisateur connecté : l'écran d'authentification doit être affiché.
     */
    public static final class Unauthenticated extends AuthSessionState {
        public static final Unauthenticated INSTANCE = new Unauthenticated();

        private Unauthenticated() {
        }
    }

    /**
     * Utilisateur authentifié avec session persistée valide.
     */
    public static final class Authenticated extends AuthSessionState {
        @NonNull
        public final User user;

        public Authenticated(@NonNull User user) {
            this.user = user;
        }
    }
}
