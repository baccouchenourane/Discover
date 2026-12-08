package com.example.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;
import com.example.data.local.DiscoverDao;
import com.example.data.local.DiscoverDatabase;
import com.example.data.local.InitialDataSeed;
import com.example.data.model.Episode;
import com.example.data.model.EpisodeWithVisuals;
import com.example.data.model.Favorite;
import com.example.data.model.ListeningHistory;
import com.example.data.model.PlaybackProgress;
import com.example.data.model.UserProfile;
import com.example.data.model.VisualResource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Dépôt central d'accès aux données Room : épisodes, visuels synchronisés,
 * favoris, progression de lecture et historique d'écoute.
 */
public class DiscoverRepository {

    private final DiscoverDao dao;

    public DiscoverRepository(@NonNull DiscoverDao dao) {
        this.dao = dao;
    }

    @NonNull
    public LiveData<List<Episode>> getAllEpisodes() {
        return dao.getAllEpisodes();
    }

    @NonNull
    public LiveData<List<Episode>> getFavoriteEpisodes() {
        return dao.getFavoriteEpisodes();
    }

    @NonNull
    public LiveData<List<Long>> getFavoriteEpisodeIds() {
        return dao.getFavoriteEpisodeIds();
    }

    @NonNull
    public LiveData<List<PlaybackProgress>> getAllProgress() {
        return dao.getAllProgress();
    }

    @NonNull
    public LiveData<List<ListeningHistory>> getAllListeningHistory() {
        return dao.getAllListeningHistory();
    }

    @NonNull
    public LiveData<List<Episode>> getRecentListeningEpisodes() {
        return dao.getRecentListeningEpisodes();
    }

    @NonNull
    public LiveData<Episode> getEpisodeById(long id) {
        return dao.getEpisodeById(id);
    }

    @NonNull
    public LiveData<EpisodeWithVisuals> getEpisodeWithVisuals(long id) {
        return dao.getEpisodeWithVisuals(id);
    }

    @WorkerThread
    @Nullable
    public Episode getEpisodeByIdSync(long id) {
        return dao.getEpisodeByIdSync(id);
    }

    /**
     * Retourne les visuels d'un épisode triés par horodatage croissant.
     */
    @WorkerThread
    @NonNull
    public List<VisualResource> getVisualsForEpisodeSync(long episodeId) {
        return dao.getVisualsForEpisodeSync(episodeId);
    }

    /**
     * Ajoute ou retire un épisode des favoris enregistrés dans SQLite.
     */
    @WorkerThread
    public void toggleFavorite(long episodeId) {
        if (dao.isFavoriteSync(episodeId)) {
            dao.removeFavorite(episodeId);
        } else {
            dao.addFavorite(new Favorite(episodeId));
        }
    }

    @WorkerThread
    @Nullable
    public PlaybackProgress getProgressSync(long episodeId) {
        return dao.getProgressSync(episodeId);
    }

    /**
     * Enregistre la position de lecture (en secondes) pour un épisode donné.
     */
    @WorkerThread
    public void saveProgress(long episodeId, int positionSeconds) {
        dao.saveProgress(new PlaybackProgress(episodeId, positionSeconds));
    }

    /**
     * Enregistre ou met à jour l'entrée d'historique d'écoute dans SQLite.
     */
    @WorkerThread
    public void recordListening(long episodeId, long timestamp) {
        dao.upsertListeningHistory(episodeId, timestamp);
    }

    @WorkerThread
    public void recordListening(long episodeId) {
        recordListening(episodeId, System.currentTimeMillis());
    }

    @WorkerThread
    public void clearListeningHistory() {
        dao.clearListeningHistory();
    }

    /**
     * Garantit que le catalogue initial, les visuels et le profil par défaut sont présents en base.
     */
    @WorkerThread
    public void ensureDataSeeded() {
        Set<Long> existingEpisodeIds = new HashSet<>(dao.getAllEpisodeIdsSync());
        List<Episode> missingEpisodes = new ArrayList<>();
        for (Episode ep : InitialDataSeed.getEpisodes()) {
            if (!existingEpisodeIds.contains(ep.id)) {
                missingEpisodes.add(ep);
            }
        }
        if (!missingEpisodes.isEmpty()) {
            dao.insertEpisodes(missingEpisodes);
        }

        Set<Long> existingVisualIds = new HashSet<>(dao.getAllVisualIdsSync());
        List<VisualResource> missingVisuals = new ArrayList<>();
        for (VisualResource vr : InitialDataSeed.getVisualResources()) {
            if (!existingVisualIds.contains(vr.id)) {
                missingVisuals.add(vr);
            }
        }
        if (!missingVisuals.isEmpty()) {
            dao.insertVisualResources(missingVisuals);
        }

        if (dao.getUserProfileSync() == null) {
            dao.upsertUserProfile(
                    new UserProfile(
                            1L,
                            DiscoverDatabase.DEFAULT_PROFILE_NAME,
                            DiscoverDatabase.DEFAULT_PROFILE_TOPICS_CSV
                    )
            );
        }
    }
}
