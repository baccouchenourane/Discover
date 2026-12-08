package com.example.data.repository;

import androidx.annotation.NonNull;
import com.example.data.model.User;

/**
 * Résultat d'une tentative d'inscription ou de connexion locale.
 */
public abstract class AuthResult {

    private AuthResult() {
        // Hiérarchie fermée
    }

    /**
     * Authentification réussie avec l'utilisateur chargé depuis SQLite.
     */
    public static final class Success extends AuthResult {
        @NonNull
        public final User user;

        public Success(@NonNull User user) {
            this.user = user;
        }
    }

    /**
     * Échec de validation ou d'authentification accompagné d'un message explicite en français.
     */
    public static final class Error extends AuthResult {
        @NonNull
        public final String message;
        @NonNull
        public final AuthErrorField field;

        public Error(@NonNull String message, @NonNull AuthErrorField field) {
            this.message = message;
            this.field = field;
        }

        public Error(@NonNull String message) {
            this(message, AuthErrorField.GENERAL);
        }
    }
}
