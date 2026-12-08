package com.example.utils;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.regex.Pattern;

/**
 * Centralise la validation des saisies utilisateur et la vérification de connectivité réseau
 * afin d'éviter tout plantage et de renvoyer des messages d'erreur explicites en français.
 */
public final class InputValidator {

    public static final int MIN_PROFILE_NAME_LENGTH = 2;
    public static final int MAX_PROFILE_NAME_LENGTH = 40;
    public static final int MIN_USERNAME_LENGTH = 3;
    public static final int MAX_USERNAME_LENGTH = 30;
    public static final int MIN_PASSWORD_LENGTH = 6;
    public static final int MAX_PASSWORD_LENGTH = 64;
    public static final int MAX_CHAT_QUESTION_LENGTH = 500;

    private static final Pattern PROFILE_NAME_PATTERN =
            Pattern.compile("^[\\p{L}][\\p{L}\\p{N}\\s'\\-.]*$");
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[\\p{L}\\p{N}][\\p{L}\\p{N}._\\-\\s]*$");

    private InputValidator() {
        // Classe utilitaire non instanciable
    }

    /**
     * Valide un nom affiché saisi dans l'écran Profil (2 à 40 caractères).
     *
     * @return Message d'erreur en français, ou {@code null} si la saisie est valide.
     */
    @Nullable
    public static String validateProfileName(@Nullable String rawName) {
        String trimmed = rawName == null ? "" : rawName.trim();
        if (trimmed.isEmpty()) {
            return "Le nom du profil ne peut pas être vide.";
        }
        if (trimmed.length() < MIN_PROFILE_NAME_LENGTH) {
            return "Le nom doit contenir au moins " + MIN_PROFILE_NAME_LENGTH + " caractères.";
        }
        if (trimmed.length() > MAX_PROFILE_NAME_LENGTH) {
            return "Le nom ne doit pas dépasser " + MAX_PROFILE_NAME_LENGTH + " caractères.";
        }
        if (!PROFILE_NAME_PATTERN.matcher(trimmed).matches()) {
            return "Saisie invalide : commencez par une lettre et évitez les caractères spéciaux.";
        }
        return null;
    }

    /**
     * Valide un nom d'utilisateur pour l'inscription et la connexion (3 à 30 caractères).
     *
     * @return Message d'erreur en français, ou {@code null} si le nom est valide.
     */
    @Nullable
    public static String validateUsername(@Nullable String rawUsername) {
        String trimmed = rawUsername == null ? "" : rawUsername.trim();
        if (trimmed.isEmpty()) {
            return "Le nom d'utilisateur ne peut pas être vide.";
        }
        if (trimmed.length() < MIN_USERNAME_LENGTH) {
            return "Le nom d'utilisateur doit contenir au moins " + MIN_USERNAME_LENGTH + " caractères.";
        }
        if (trimmed.length() > MAX_USERNAME_LENGTH) {
            return "Le nom d'utilisateur ne doit pas dépasser " + MAX_USERNAME_LENGTH + " caractères.";
        }
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            return "Nom d'utilisateur invalide : utilisez uniquement lettres, chiffres, espaces, points ou tirets.";
        }
        return null;
    }

    /**
     * Valide un mot de passe lors de l'inscription ou de la connexion (6 à 64 caractères).
     *
     * @return Message d'erreur en français, ou {@code null} si le mot de passe est valide.
     */
    @Nullable
    public static String validatePassword(@Nullable String rawPassword) {
        if (rawPassword == null || rawPassword.trim().isEmpty()) {
            return "Le mot de passe ne peut pas être vide.";
        }
        if (rawPassword.length() < MIN_PASSWORD_LENGTH) {
            return "Le mot de passe doit contenir au moins " + MIN_PASSWORD_LENGTH + " caractères.";
        }
        if (rawPassword.length() > MAX_PASSWORD_LENGTH) {
            return "Le mot de passe ne doit pas dépasser " + MAX_PASSWORD_LENGTH + " caractères.";
        }
        return null;
    }

    /**
     * Valide une question envoyée à l'assistant IA d'un épisode (non vide, <= 500 caractères).
     *
     * @return Message d'erreur en français, ou {@code null} si la question est valide.
     */
    @Nullable
    public static String validateChatQuestion(@Nullable String rawQuestion) {
        String trimmed = rawQuestion == null ? "" : rawQuestion.trim();
        if (trimmed.isEmpty()) {
            return "Veuillez saisir une question avant d'envoyer.";
        }
        if (trimmed.length() > MAX_CHAT_QUESTION_LENGTH) {
            return "La question ne doit pas dépasser " + MAX_CHAT_QUESTION_LENGTH + " caractères.";
        }
        return null;
    }

    /**
     * Normalise une requête de recherche en supprimant les espaces superflus.
     */
    @NonNull
    public static String normalizeSearchQuery(@Nullable String rawQuery) {
        return rawQuery == null ? "" : rawQuery.trim();
    }

    /**
     * Indique si une connexion réseau disposant d'un accès Internet est active.
     */
    @SuppressWarnings("deprecation")
    public static boolean isNetworkAvailable(@NonNull Context context) {
        try {
            ConnectivityManager cm =
                    (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return true;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Network network = cm.getActiveNetwork();
                if (network == null) {
                    return false;
                }
                NetworkCapabilities capabilities = cm.getNetworkCapabilities(network);
                return capabilities != null
                        && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            } else {
                NetworkInfo info = cm.getActiveNetworkInfo();
                return info != null && info.isConnected();
            }
        } catch (Exception ignored) {
            return true;
        }
    }
}
