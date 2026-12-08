package com.example.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import com.example.data.model.Episode;
import com.example.data.model.EpisodeWithVisuals;
import com.example.data.model.Favorite;
import com.example.data.model.ListeningHistory;
import com.example.data.model.PlaybackProgress;
import com.example.data.model.User;
import com.example.data.model.UserProfile;
import com.example.data.model.VisualResource;
import java.util.List;

/**
 * DAO principal Room regroupant les opérations SQLite réactives (LiveData) et synchrones
 * sur le catalogue, les visuels, les favoris, la progression, l'historique et les utilisateurs.
 */
@Dao
public interface DiscoverDao {

    // --- Épisodes ---

    @Query("SELECT * FROM episodes ORDER BY id ASC")
    LiveData<List<Episode>> getAllEpisodes();

    @Query("SELECT * FROM episodes ORDER BY id ASC")
    List<Episode> getAllEpisodesSync();

    @Query("SELECT * FROM episodes WHERE id = :id LIMIT 1")
    LiveData<Episode> getEpisodeById(long id);

    @Query("SELECT * FROM episodes WHERE id = :id LIMIT 1")
    Episode getEpisodeByIdSync(long id);

    @Query("SELECT * FROM episodes WHERE category = :category ORDER BY id ASC")
    LiveData<List<Episode>> getEpisodesByCategory(String category);

    @Query("SELECT * FROM episodes WHERE level = :level ORDER BY id ASC")
    LiveData<List<Episode>> getEpisodesByLevel(String level);

    @Query("SELECT * FROM episodes WHERE title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%' OR tags LIKE '%' || :query || '%' ORDER BY id ASC")
    LiveData<List<Episode>> searchEpisodes(String query);

    @Transaction
    @Query("SELECT * FROM episodes WHERE id = :id LIMIT 1")
    LiveData<EpisodeWithVisuals> getEpisodeWithVisuals(long id);

    @Query("SELECT COUNT(*) FROM episodes")
    int getEpisodeCount();

    @Query("SELECT id FROM episodes")
    List<Long> getAllEpisodeIdsSync();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertEpisodes(List<Episode> episodes);

    // --- Ressources visuelles ---

    @Query("SELECT * FROM visual_resources WHERE episode_id = :episodeId ORDER BY timestamp ASC")
    LiveData<List<VisualResource>> getVisualsForEpisode(long episodeId);

    @Query("SELECT * FROM visual_resources WHERE episode_id = :episodeId ORDER BY timestamp ASC")
    List<VisualResource> getVisualsForEpisodeSync(long episodeId);

    @Query("SELECT id FROM visual_resources")
    List<Long> getAllVisualIdsSync();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertVisualResources(List<VisualResource> resources);

    // --- Favoris ---

    @Query("SELECT episode_id FROM favorites")
    LiveData<List<Long>> getFavoriteEpisodeIds();

    @Query("SELECT episode_id FROM favorites")
    List<Long> getFavoriteEpisodeIdsSync();

    @Query("SELECT e.* FROM episodes e INNER JOIN favorites f ON e.id = f.episode_id ORDER BY f.id DESC")
    LiveData<List<Episode>> getFavoriteEpisodes();

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE episode_id = :episodeId)")
    LiveData<Boolean> isFavorite(long episodeId);

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE episode_id = :episodeId)")
    boolean isFavoriteSync(long episodeId);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void addFavorite(Favorite favorite);

    @Query("DELETE FROM favorites WHERE episode_id = :episodeId")
    void removeFavorite(long episodeId);

    // --- Progression de lecture ---

    @Query("SELECT * FROM playback_progress WHERE episode_id = :episodeId LIMIT 1")
    LiveData<PlaybackProgress> getProgress(long episodeId);

    @Query("SELECT * FROM playback_progress WHERE episode_id = :episodeId LIMIT 1")
    PlaybackProgress getProgressSync(long episodeId);

    @Query("SELECT * FROM playback_progress ORDER BY position_seconds DESC")
    LiveData<List<PlaybackProgress>> getAllProgress();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveProgress(PlaybackProgress progress);

    @Query("DELETE FROM playback_progress WHERE episode_id = :episodeId")
    void clearProgress(long episodeId);

    // --- Historique d'écoute ---

    @Query("SELECT * FROM listening_history ORDER BY last_played_at DESC")
    LiveData<List<ListeningHistory>> getAllListeningHistory();

    @Query("SELECT * FROM listening_history ORDER BY last_played_at DESC")
    List<ListeningHistory> getAllListeningHistorySync();

    @Query("SELECT e.* FROM episodes e INNER JOIN listening_history h ON e.id = h.episode_id ORDER BY h.last_played_at DESC")
    LiveData<List<Episode>> getRecentListeningEpisodes();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertListeningHistory(ListeningHistory history);

    @Query("DELETE FROM listening_history WHERE episode_id = :episodeId")
    void deleteListeningHistory(long episodeId);

    /**
     * Remplace l'horodatage d'écoute d'un épisode de manière atomique sans doublon.
     */
    @Transaction
    default void upsertListeningHistory(long episodeId, long lastPlayedAt) {
        deleteListeningHistory(episodeId);
        insertListeningHistory(new ListeningHistory(episodeId, lastPlayedAt));
    }

    @Query("DELETE FROM listening_history")
    void clearListeningHistory();

    // --- Profil utilisateur & Préférences ---

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    LiveData<UserProfile> getUserProfile();

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    UserProfile getUserProfileSync();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertUserProfile(UserProfile profile);

    // --- Comptes utilisateurs locaux (Authentification) ---

    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insertUser(User user);

    @Query("SELECT * FROM users WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    User getUserByUsername(String username);

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    LiveData<User> getUserById(long userId);

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    User getUserByIdSync(long userId);
}
