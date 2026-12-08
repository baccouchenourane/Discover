package com.example.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import com.example.data.local.DiscoverDao;
import com.example.data.local.DiscoverDatabase;
import com.example.data.model.UserProfile;
import com.example.utils.InputValidator;
import com.example.utils.RecommendedEpisodeScore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Gère la persistance du profil et des préférences thématiques dans Room (SQLite)
 * ainsi que le cache local de recommandations IA sur 24 heures dans SharedPreferences.
 */
public class UserPreferencesRepository {

    public static final List<String> AVAILABLE_TOPICS = Collections.unmodifiableList(
            Arrays.asList(
                    "NASA",
                    "Sciences",
                    "Histoire",
                    "IA",
                    "Psychologie",
                    "Philosophie",
                    "Culture générale"
            )
    );

    public static final Set<String> DEFAULT_TOPICS = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    "NASA",
                    "Sciences",
                    "Histoire",
                    "IA",
                    "Psychologie",
                    "Philosophie"
            ))
    );

    public static final long RECOMMENDATIONS_CACHE_TTL_MS = 24L * 60L * 60L * 1000L;

    private static final String DEFAULT_USER_NAME = DiscoverDatabase.DEFAULT_PROFILE_NAME;
    private static final String PREFS_NAME = "discover_user_prefs";
    private static final String KEY_AI_RECOMMENDATIONS_CACHE = "ai_recommendations_cache_v1";

    private final SharedPreferences preferences;
    private final DiscoverDao dao;
    private final MediatorLiveData<Set<String>> preferredTopicsLiveData = new MediatorLiveData<>();
    private final MediatorLiveData<String> userNameLiveData = new MediatorLiveData<>();

    public UserPreferencesRepository(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        this.preferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.dao = DiscoverDatabase.getDatabase(appContext).discoverDao();

        preferredTopicsLiveData.setValue(DEFAULT_TOPICS);
        userNameLiveData.setValue(DEFAULT_USER_NAME);

        LiveData<UserProfile> profileSource = dao.getUserProfile();
        preferredTopicsLiveData.addSource(profileSource,
                profile -> preferredTopicsLiveData.setValue(parseTopics(profile)));
        userNameLiveData.addSource(profileSource,
                profile -> userNameLiveData.setValue(parseDisplayName(profile)));
    }

    @NonNull
    public LiveData<Set<String>> getPreferredTopics() {
        return preferredTopicsLiveData;
    }

    @NonNull
    public LiveData<String> getUserName() {
        return userNameLiveData;
    }

    /**
     * Active ou désactive un thème favori tout en conservant au moins un thème sélectionné.
     */
    @WorkerThread
    public void toggleTopic(@NonNull String topic) {
        if (!AVAILABLE_TOPICS.contains(topic)) {
            return;
        }
        UserProfile existing = dao.getUserProfileSync();
        Set<String> currentTopics = new LinkedHashSet<>(parseTopics(existing));

        if (currentTopics.contains(topic)) {
            if (currentTopics.size() > 1) {
                currentTopics.remove(topic);
            }
        } else {
            currentTopics.add(topic);
        }

        String displayName = parseDisplayName(existing);
        dao.upsertUserProfile(new UserProfile(1L, displayName, joinTopicsCsv(currentTopics)));
    }

    /**
     * Valide et enregistre le nom affiché du profil utilisateur dans Room (SQLite).
     *
     * @return {@code true} si la mise à jour a été acceptée et enregistrée, {@code false} sinon.
     */
    @WorkerThread
    public boolean updateUserName(@NonNull String newName) {
        if (InputValidator.validateProfileName(newName) != null) {
            return false;
        }
        String trimmed = newName.trim();
        UserProfile existing = dao.getUserProfileSync();
        Set<String> topics = parseTopics(existing);
        dao.upsertUserProfile(new UserProfile(1L, trimmed, joinTopicsCsv(topics)));
        return true;
    }

    /**
     * Lit le cache local des recommandations IA s'il existe et reste valide au format JSON.
     */
    @WorkerThread
    @Nullable
    public CachedAiRecommendations getCachedRecommendations() {
        String raw = preferences.getString(KEY_AI_RECOMMENDATIONS_CACHE, null);
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            JSONObject json = new JSONObject(raw);
            String signature = json.getString("signature");
            long cachedAtMs = json.getLong("cachedAtMs");
            String headline = json.getString("headline");
            JSONArray arr = json.getJSONArray("ranked");
            List<RecommendedEpisodeScore> ranked = new ArrayList<>(arr.length());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.getJSONObject(i);
                ranked.add(new RecommendedEpisodeScore(
                        item.getLong("episodeId"),
                        item.optString("reason", "")
                ));
            }
            return new CachedAiRecommendations(signature, cachedAtMs, headline, ranked);
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * Vérifie si le cache de recommandations correspond à la signature actuelle et a moins de 24 h.
     */
    public boolean isRecommendationCacheValid(
            @NonNull CachedAiRecommendations cache,
            @NonNull String currentSignature,
            long nowMs
    ) {
        return cache.signature.equals(currentSignature)
                && nowMs >= cache.cachedAtMs
                && (nowMs - cache.cachedAtMs) < RECOMMENDATIONS_CACHE_TTL_MS;
    }

    public boolean isRecommendationCacheValid(
            @NonNull CachedAiRecommendations cache,
            @NonNull String currentSignature
    ) {
        return isRecommendationCacheValid(cache, currentSignature, System.currentTimeMillis());
    }

    /**
     * Enregistre localement les recommandations IA générées avec leur horodatage.
     */
    @WorkerThread
    public void saveCachedRecommendations(
            @NonNull String signature,
            @NonNull String headline,
            @NonNull List<RecommendedEpisodeScore> ranked,
            long cachedAtMs
    ) {
        try {
            JSONArray arr = new JSONArray();
            for (RecommendedEpisodeScore score : ranked) {
                JSONObject obj = new JSONObject();
                obj.put("episodeId", score.episodeId);
                obj.put("reason", score.reason);
                arr.put(obj);
            }
            JSONObject payload = new JSONObject();
            payload.put("signature", signature);
            payload.put("cachedAtMs", cachedAtMs);
            payload.put("headline", headline);
            payload.put("ranked", arr);

            preferences.edit().putString(KEY_AI_RECOMMENDATIONS_CACHE, payload.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    @WorkerThread
    public void saveCachedRecommendations(
            @NonNull String signature,
            @NonNull String headline,
            @NonNull List<RecommendedEpisodeScore> ranked
    ) {
        saveCachedRecommendations(signature, headline, ranked, System.currentTimeMillis());
    }

    @NonNull
    private Set<String> parseTopics(@Nullable UserProfile profile) {
        if (profile == null || profile.preferredTopics.trim().isEmpty()) {
            return DEFAULT_TOPICS;
        }
        Set<String> parsed = new LinkedHashSet<>();
        String[] parts = profile.preferredTopics.split(",");
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                parsed.add(trimmed);
            }
        }
        return parsed.isEmpty() ? DEFAULT_TOPICS : Collections.unmodifiableSet(parsed);
    }

    @NonNull
    private String parseDisplayName(@Nullable UserProfile profile) {
        if (profile == null || profile.displayName.trim().isEmpty()) {
            return DEFAULT_USER_NAME;
        }
        return profile.displayName;
    }

    @NonNull
    private String joinTopicsCsv(@NonNull Set<String> topics) {
        StringBuilder sb = new StringBuilder();
        for (String topic : topics) {
            if (sb.length() > 0) {
                sb.append(",");
            }
            sb.append(topic);
        }
        return sb.toString();
    }
}
