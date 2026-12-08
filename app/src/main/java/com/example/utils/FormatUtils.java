package com.example.utils;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fonctions utilitaires pour le formatage des durées et la résolution avec cache
 * des identifiants de ressources drawable locales.
 */
public final class FormatUtils {

    private static final ConcurrentHashMap<String, Integer> DRAWABLE_ID_CACHE =
            new ConcurrentHashMap<>();

    private FormatUtils() {
        // Classe utilitaire non instanciable
    }

    /**
     * Formate une durée en secondes au format {@code MM:SS}.
     */
    @NonNull
    public static String formatSeconds(int seconds) {
        int safeSeconds = Math.max(0, seconds);
        int m = safeSeconds / 60;
        int s = safeSeconds % 60;
        return String.format(Locale.getDefault(), "%02d:%02d", m, s);
    }

    /**
     * Formate une durée en secondes en minutes arrondies à l'entier supérieur (ex. {@code 15 min}).
     */
    @NonNull
    public static String formatDurationMinutes(int seconds) {
        int m = (Math.max(0, seconds) + 59) / 60;
        return m + " min";
    }

    /**
     * Résout et met en cache l'identifiant drawable Android correspondant au nom de fichier.
     */
    public static int resolveDrawableId(@NonNull Context context, @Nullable String resName) {
        if (resName == null || resName.isEmpty()) {
            return 0;
        }
        String cacheKey = context.getPackageName() + ":" + resName;
        Integer cached = DRAWABLE_ID_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        String cleanName = resName
                .replace(".jpg", "")
                .replace(".png", "")
                .replace(".webp", "");
        int id = context.getResources().getIdentifier(cleanName, "drawable", context.getPackageName());

        int resolved;
        if (id != 0) {
            resolved = id;
        } else if (cleanName.contains("voyager")) {
            resolved = context.getResources().getIdentifier(
                    "cover_nasa_voyager", "drawable", context.getPackageName());
        } else if (cleanName.contains("dark_side")
                || cleanName.contains("euclid")
                || cleanName.contains("roman")
                || cleanName.contains("nasa")) {
            resolved = context.getResources().getIdentifier(
                    "cover_nasa_dark_side", "drawable", context.getPackageName());
        } else if (cleanName.contains("psychology")) {
            resolved = context.getResources().getIdentifier(
                    "cover_psychology", "drawable", context.getPackageName());
        } else if (cleanName.contains("science")) {
            resolved = context.getResources().getIdentifier(
                    "cover_science", "drawable", context.getPackageName());
        } else if (cleanName.contains("philosophy")) {
            resolved = context.getResources().getIdentifier(
                    "cover_philosophy", "drawable", context.getPackageName());
        } else if (cleanName.contains("history") || cleanName.contains("alexandria")) {
            resolved = context.getResources().getIdentifier(
                    "cover_history", "drawable", context.getPackageName());
        } else {
            resolved = context.getResources().getIdentifier(
                    "cover_psychology", "drawable", context.getPackageName());
        }

        if (resolved != 0) {
            DRAWABLE_ID_CACHE.put(cacheKey, resolved);
        }
        return resolved;
    }
}
