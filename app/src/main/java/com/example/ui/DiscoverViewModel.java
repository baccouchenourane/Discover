package com.example.ui;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import com.example.data.local.DiscoverDatabase;
import com.example.data.local.EpisodeTranscriptSeed;
import com.example.data.model.Episode;
import com.example.data.model.EpisodeWithVisuals;
import com.example.data.model.ListeningHistory;
import com.example.data.model.PlaybackProgress;
import com.example.data.model.TranscriptSegment;
import com.example.data.model.VisualResource;
import com.example.data.repository.CachedAiRecommendations;
import com.example.data.repository.DiscoverRepository;
import com.example.data.repository.UserPreferencesRepository;
import com.example.ui.player.AudioPlaybackManager;
import com.example.utils.AiChatMessage;
import com.example.utils.EpisodeAiService;
import com.example.utils.InputValidator;
import com.example.utils.RecommendationBatch;
import com.example.utils.RecommendedEpisodeScore;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * ViewModel principal de DISCOVER orchestrant les flux Room/préférences, la navigation,
 * la lecture audio-visuelle et les fonctionnalités d'intelligence artificielle (recommandations et chat).
 */
public class DiscoverViewModel extends AndroidViewModel {

    private static final String TAG = "DiscoverViewModel";

    private final ExecutorService ioExecutor = Executors.newFixedThreadPool(3);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final DiscoverDatabase database;
    private final DiscoverRepository repository;
    private final UserPreferencesRepository preferencesRepository;
    private final EpisodeAiService aiService = new EpisodeAiService();
    private final AudioPlaybackManager playbackManager;

    private final List<Screen> screenStack = new ArrayList<>();
    private final MutableLiveData<Screen> currentScreen = new MutableLiveData<>(Screen.MainNav.INSTANCE);
    private final MutableLiveData<DiscoverTab> currentTab = new MutableLiveData<>(DiscoverTab.HOME);

    private final MutableLiveData<String> searchQuery = new MutableLiveData<>("");
    private final MutableLiveData<String> selectedCategory = new MutableLiveData<>("Toutes");

    private final MutableLiveData<String> catalogSearchQuery = new MutableLiveData<>("");
    private final MutableLiveData<String> catalogSelectedCategory = new MutableLiveData<>("Toutes");

    private final MutableLiveData<VisualResource> inspectedVisual = new MutableLiveData<>(null);

    // --- État du chat IA contextuel par épisode ---
    private final MutableLiveData<Episode> chatEpisode = new MutableLiveData<>(null);
    private final MutableLiveData<Map<Long, List<AiChatMessage>>> chatMessagesByEpisode =
            new MutableLiveData<>(Collections.emptyMap());
    private final MediatorLiveData<List<AiChatMessage>> chatMessages = new MediatorLiveData<>();
    private final MutableLiveData<Boolean> isChatLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> chatError = new MutableLiveData<>(null);

    @Nullable
    private String lastUserQuestion;
    @Nullable
    private EpisodeAiService.AiCancellable activeChatCancellable;
    private final AtomicLong activeChatRequestToken = new AtomicLong(0L);

    // --- État des recommandations intelligentes ---
    private final MutableLiveData<RecommendationUiState> recommendationState =
            new MutableLiveData<>(RecommendationUiState.Loading.INSTANCE);
    @Nullable
    private String lastRecommendationSignature;
    @Nullable
    private Future<?> recommendationFuture;
    private final AtomicLong activeRecommendationToken = new AtomicLong(0L);

    // --- Flux de données observables ---
    private final LiveData<String> userName;
    private final LiveData<Set<String>> preferredTopics;
    private final LiveData<List<Episode>> allEpisodes;
    private final LiveData<List<Episode>> favoriteEpisodes;
    private final MediatorLiveData<Set<Long>> favoriteEpisodeIds = new MediatorLiveData<>();
    private final LiveData<List<PlaybackProgress>> allProgress;
    private final LiveData<List<ListeningHistory>> allListeningHistory;
    private final LiveData<List<Episode>> recentListeningEpisodes;
    private final MediatorLiveData<Map<Long, Integer>> progressMap = new MediatorLiveData<>();
    private final MediatorLiveData<List<Episode>> filteredEpisodes = new MediatorLiveData<>();
    private final MediatorLiveData<List<Episode>> catalogFilteredEpisodes = new MediatorLiveData<>();

    private final MediatorLiveData<Void> recommendationTrigger = new MediatorLiveData<>();
    private final Observer<Void> recommendationTriggerObserver = unused -> {};
    private final Observer<Map<Long, Integer>> progressKeepAliveObserver = unused -> {};

    public DiscoverViewModel(@NonNull Application application) {
        super(application);
        screenStack.add(Screen.MainNav.INSTANCE);

        this.database = DiscoverDatabase.getDatabase(application);
        this.repository = new DiscoverRepository(database.discoverDao());
        this.preferencesRepository = new UserPreferencesRepository(application);
        this.playbackManager = new AudioPlaybackManager(application, (episodeId, positionSeconds) ->
                ioExecutor.execute(() -> repository.saveProgress(episodeId, positionSeconds))
        );

        this.userName = preferencesRepository.getUserName();
        this.preferredTopics = preferencesRepository.getPreferredTopics();
        this.allEpisodes = repository.getAllEpisodes();
        this.favoriteEpisodes = repository.getFavoriteEpisodes();
        this.allProgress = repository.getAllProgress();
        this.allListeningHistory = repository.getAllListeningHistory();
        this.recentListeningEpisodes = repository.getRecentListeningEpisodes();

        // Conversion List<Long> -> Set<Long> pour les favoris
        favoriteEpisodeIds.setValue(Collections.emptySet());
        favoriteEpisodeIds.addSource(repository.getFavoriteEpisodeIds(), ids -> {
            Set<Long> set = new HashSet<>();
            if (ids != null) {
                set.addAll(ids);
            }
            favoriteEpisodeIds.setValue(Collections.unmodifiableSet(set));
        });

        // Conversion List<PlaybackProgress> -> Map<Long, Integer>
        progressMap.setValue(Collections.emptyMap());
        progressMap.addSource(allProgress, progressList -> {
            Map<Long, Integer> map = new HashMap<>();
            if (progressList != null) {
                for (PlaybackProgress item : progressList) {
                    map.put(item.episode_id, item.position_seconds);
                }
            }
            progressMap.setValue(Collections.unmodifiableMap(map));
        });
        progressMap.observeForever(progressKeepAliveObserver);

        // Filtrage réactif de l'accueil
        filteredEpisodes.setValue(Collections.emptyList());
        filteredEpisodes.addSource(allEpisodes, eps -> recomputeHomeFilter());
        filteredEpisodes.addSource(selectedCategory, cat -> recomputeHomeFilter());
        filteredEpisodes.addSource(searchQuery, q -> recomputeHomeFilter());

        // Filtrage réactif indépendant du catalogue Explorer
        catalogFilteredEpisodes.setValue(Collections.emptyList());
        catalogFilteredEpisodes.addSource(allEpisodes, eps -> recomputeCatalogFilter());
        catalogFilteredEpisodes.addSource(catalogSelectedCategory, cat -> recomputeCatalogFilter());
        catalogFilteredEpisodes.addSource(catalogSearchQuery, q -> recomputeCatalogFilter());

        // Messages du chat IA pour l'épisode actuellement ouvert
        chatMessages.setValue(Collections.emptyList());
        chatMessages.addSource(chatEpisode, ep -> recomputeChatMessages());
        chatMessages.addSource(chatMessagesByEpisode, map -> recomputeChatMessages());

        // Déclencheur automatique des recommandations IA dès chargement des préférences/historique
        recommendationTrigger.addSource(allEpisodes, eps -> onRecommendationInputsChanged());
        recommendationTrigger.addSource(preferredTopics, topics -> onRecommendationInputsChanged());
        recommendationTrigger.addSource(allListeningHistory, hist -> onRecommendationInputsChanged());
        recommendationTrigger.addSource(favoriteEpisodeIds, favs -> onRecommendationInputsChanged());
        recommendationTrigger.observeForever(recommendationTriggerObserver);

        // Vérification et peuplement initial de la base Room
        ioExecutor.execute(repository::ensureDataSeeded);
    }

    // --- Getters publics exposés à la couche UI (Fragments / Activity) ---

    @NonNull
    public DiscoverRepository getRepository() {
        return repository;
    }

    @NonNull
    public AudioPlaybackManager getPlaybackManager() {
        return playbackManager;
    }

    @NonNull
    public LiveData<Screen> getCurrentScreen() {
        return currentScreen;
    }

    @NonNull
    public LiveData<DiscoverTab> getCurrentTab() {
        return currentTab;
    }

    @NonNull
    public LiveData<String> getSearchQuery() {
        return searchQuery;
    }

    @NonNull
    public LiveData<String> getSelectedCategory() {
        return selectedCategory;
    }

    @NonNull
    public LiveData<String> getCatalogSearchQuery() {
        return catalogSearchQuery;
    }

    @NonNull
    public LiveData<String> getCatalogSelectedCategory() {
        return catalogSelectedCategory;
    }

    @NonNull
    public LiveData<VisualResource> getInspectedVisual() {
        return inspectedVisual;
    }

    @NonNull
    public LiveData<Episode> getChatEpisode() {
        return chatEpisode;
    }

    @NonNull
    public LiveData<List<AiChatMessage>> getChatMessages() {
        return chatMessages;
    }

    @NonNull
    public LiveData<Boolean> getIsChatLoading() {
        return isChatLoading;
    }

    @NonNull
    public LiveData<String> getChatError() {
        return chatError;
    }

    @NonNull
    public LiveData<RecommendationUiState> getRecommendationState() {
        return recommendationState;
    }

    @NonNull
    public LiveData<String> getUserName() {
        return userName;
    }

    @NonNull
    public LiveData<Set<String>> getPreferredTopics() {
        return preferredTopics;
    }

    @NonNull
    public LiveData<List<Episode>> getAllEpisodes() {
        return allEpisodes;
    }

    @NonNull
    public LiveData<List<Episode>> getFavoriteEpisodes() {
        return favoriteEpisodes;
    }

    @NonNull
    public LiveData<Set<Long>> getFavoriteEpisodeIds() {
        return favoriteEpisodeIds;
    }

    @NonNull
    public LiveData<List<PlaybackProgress>> getAllProgress() {
        return allProgress;
    }

    @NonNull
    public LiveData<List<ListeningHistory>> getAllListeningHistory() {
        return allListeningHistory;
    }

    @NonNull
    public LiveData<List<Episode>> getRecentListeningEpisodes() {
        return recentListeningEpisodes;
    }

    @NonNull
    public LiveData<Map<Long, Integer>> getProgressMap() {
        return progressMap;
    }

    @NonNull
    public LiveData<List<Episode>> getFilteredEpisodes() {
        return filteredEpisodes;
    }

    @NonNull
    public LiveData<List<Episode>> getCatalogFilteredEpisodes() {
        return catalogFilteredEpisodes;
    }

    @NonNull
    public LiveData<Episode> getEpisodeById(long id) {
        return repository.getEpisodeById(id);
    }

    @NonNull
    public LiveData<EpisodeWithVisuals> getEpisodeWithVisuals(long id) {
        return repository.getEpisodeWithVisuals(id);
    }

    // --- Filtrage et recherche ---

    private void recomputeHomeFilter() {
        List<Episode> eps = nonNullList(allEpisodes.getValue());
        String cat = selectedCategory.getValue() != null ? selectedCategory.getValue() : "Toutes";
        String query = searchQuery.getValue() != null ? searchQuery.getValue() : "";
        filteredEpisodes.setValue(filterEpisodeList(eps, cat, query));
    }

    private void recomputeCatalogFilter() {
        List<Episode> eps = nonNullList(allEpisodes.getValue());
        String cat = catalogSelectedCategory.getValue() != null ? catalogSelectedCategory.getValue() : "Toutes";
        String query = catalogSearchQuery.getValue() != null ? catalogSearchQuery.getValue() : "";
        catalogFilteredEpisodes.setValue(filterEpisodeList(eps, cat, query));
    }

    private void recomputeChatMessages() {
        Episode ep = chatEpisode.getValue();
        Map<Long, List<AiChatMessage>> map = chatMessagesByEpisode.getValue();
        if (ep == null || map == null) {
            chatMessages.setValue(Collections.emptyList());
            return;
        }
        List<AiChatMessage> list = map.get(ep.id);
        chatMessages.setValue(list != null ? list : Collections.emptyList());
    }

    @NonNull
    private List<Episode> filterEpisodeList(
            @NonNull List<Episode> episodes,
            @NonNull String category,
            @NonNull String query
    ) {
        String normalizedQuery = InputValidator.normalizeSearchQuery(query);
        List<Episode> result = new ArrayList<>();
        for (Episode episode : episodes) {
            boolean matchesCategory = "Toutes".equals(category)
                    || episode.category.equalsIgnoreCase(category);
            boolean matchesQuery = normalizedQuery.isEmpty()
                    || containsIgnoreCase(episode.title, normalizedQuery)
                    || containsIgnoreCase(episode.description, normalizedQuery)
                    || containsIgnoreCase(episode.category, normalizedQuery)
                    || containsIgnoreCase(episode.source, normalizedQuery)
                    || containsIgnoreCase(episode.tags, normalizedQuery)
                    || containsIgnoreCase(episode.level, normalizedQuery);
            if (matchesCategory && matchesQuery) {
                result.add(episode);
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static boolean containsIgnoreCase(@NonNull String source, @NonNull String target) {
        return source.toLowerCase(Locale.ROOT).contains(target.toLowerCase(Locale.ROOT));
    }

    // --- Recommandations IA avec cache 24h ---

    private void onRecommendationInputsChanged() {
        List<Episode> episodes = nonNullList(allEpisodes.getValue());
        if (episodes.isEmpty()) {
            return;
        }
        Set<String> topics = preferredTopics.getValue() != null
                ? preferredTopics.getValue()
                : UserPreferencesRepository.DEFAULT_TOPICS;
        List<ListeningHistory> history = nonNullList(allListeningHistory.getValue());
        Set<Long> favs = favoriteEpisodeIds.getValue() != null
                ? favoriteEpisodeIds.getValue()
                : Collections.emptySet();
        Map<Long, Integer> progress = progressMap.getValue() != null
                ? progressMap.getValue()
                : Collections.emptyMap();

        String sig = buildRecommendationSignature(episodes, topics, history);
        if (!sig.equals(lastRecommendationSignature)) {
            lastRecommendationSignature = sig;
            loadRecommendationsWithCache(sig, episodes, topics, history, favs, progress);
        }
    }

    @NonNull
    private String buildRecommendationSignature(
            @NonNull List<Episode> episodes,
            @NonNull Set<String> topics,
            @NonNull List<ListeningHistory> history
    ) {
        List<Long> sortedEpIds = new ArrayList<>(episodes.size());
        for (Episode ep : episodes) {
            sortedEpIds.add(ep.id);
        }
        Collections.sort(sortedEpIds);

        List<String> sortedTopics = new ArrayList<>(topics);
        Collections.sort(sortedTopics);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sortedEpIds.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(sortedEpIds.get(i));
        }
        sb.append("|");
        for (int i = 0; i < sortedTopics.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(sortedTopics.get(i));
        }
        sb.append("|");
        int limit = Math.min(3, history.size());
        for (int i = 0; i < limit; i++) {
            if (i > 0) sb.append(",");
            sb.append(history.get(i).episodeId);
        }
        return sb.toString();
    }

    private void loadRecommendationsWithCache(
            @NonNull String signature,
            @NonNull List<Episode> episodes,
            @NonNull Set<String> topics,
            @NonNull List<ListeningHistory> history,
            @NonNull Set<Long> favoriteIds,
            @NonNull Map<Long, Integer> progress
    ) {
        if (recommendationFuture != null) {
            recommendationFuture.cancel(true);
        }
        final long token = activeRecommendationToken.incrementAndGet();

        recommendationFuture = ioExecutor.submit(() -> {
            CachedAiRecommendations cached = preferencesRepository.getCachedRecommendations();
            if (cached != null && preferencesRepository.isRecommendationCacheValid(cached, signature)) {
                Map<Long, Episode> episodeById = mapById(episodes);
                Set<Long> seenIds = new LinkedHashSet<>();
                List<RecommendedEpisodeItem> cachedItems = new ArrayList<>();
                for (RecommendedEpisodeScore score : cached.ranked) {
                    Episode ep = episodeById.get(score.episodeId);
                    if (ep != null && seenIds.add(ep.id)) {
                        cachedItems.add(new RecommendedEpisodeItem(ep, score.reason, true));
                    }
                }
                for (Episode ep : episodes) {
                    if (seenIds.add(ep.id)) {
                        cachedItems.add(new RecommendedEpisodeItem(
                                ep,
                                "À découvrir dans la catégorie " + ep.category + ".",
                                true
                        ));
                    }
                }
                if (activeRecommendationToken.get() == token) {
                    mainHandler.post(() -> {
                        if (activeRecommendationToken.get() == token) {
                            recommendationState.setValue(
                                    new RecommendationUiState.Success(cached.headline, cachedItems)
                            );
                        }
                    });
                }
                return;
            }

            fetchSmartRecommendationsInternal(token, signature, episodes, topics, history, favoriteIds, progress);
        });
    }

    /**
     * Force le recalcul des recommandations IA en ignorant le cache local.
     */
    public void refreshRecommendations() {
        List<Episode> episodes = nonNullList(allEpisodes.getValue());
        if (episodes.isEmpty()) {
            return;
        }
        Set<String> topics = preferredTopics.getValue() != null
                ? preferredTopics.getValue()
                : UserPreferencesRepository.DEFAULT_TOPICS;
        List<ListeningHistory> history = nonNullList(allListeningHistory.getValue());
        Set<Long> favs = favoriteEpisodeIds.getValue() != null
                ? favoriteEpisodeIds.getValue()
                : Collections.emptySet();
        Map<Long, Integer> progress = progressMap.getValue() != null
                ? progressMap.getValue()
                : Collections.emptyMap();

        String sig = buildRecommendationSignature(episodes, topics, history);
        lastRecommendationSignature = sig;

        if (recommendationFuture != null) {
            recommendationFuture.cancel(true);
        }
        final long token = activeRecommendationToken.incrementAndGet();
        recommendationFuture = ioExecutor.submit(() ->
                fetchSmartRecommendationsInternal(token, sig, episodes, topics, history, favs, progress)
        );
    }

    private void fetchSmartRecommendationsInternal(
            long token,
            @NonNull String signature,
            @NonNull List<Episode> episodes,
            @NonNull Set<String> topics,
            @NonNull List<ListeningHistory> history,
            @NonNull Set<Long> favoriteIds,
            @NonNull Map<Long, Integer> progress
    ) {
        if (!InputValidator.isNetworkAvailable(getApplication())) {
            List<RecommendedEpisodeItem> fallback = buildDeterministicFallback(episodes, topics, history);
            postRecommendationStateIfCurrent(token, new RecommendationUiState.Error(
                    "Aucune connexion réseau détectée. Vérifiez votre accès Internet puis réessayez.",
                    fallback
            ));
            return;
        }

        postRecommendationStateIfCurrent(token, RecommendationUiState.Loading.INSTANCE);

        try {
            RecommendationBatch batch = aiService.generateRecommendations(
                    episodes,
                    topics,
                    history,
                    favoriteIds,
                    progress
            );
            preferencesRepository.saveCachedRecommendations(signature, batch.headline, batch.ranked);
            Map<Long, Episode> episodeById = mapById(episodes);
            List<RecommendedEpisodeItem> items = new ArrayList<>();
            for (RecommendedEpisodeScore score : batch.ranked) {
                Episode ep = episodeById.get(score.episodeId);
                if (ep != null) {
                    items.add(new RecommendedEpisodeItem(ep, score.reason, true));
                }
            }
            postRecommendationStateIfCurrent(token, new RecommendationUiState.Success(batch.headline, items));
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Log.e(TAG, "Échec de la génération des recommandations IA", e);
            List<RecommendedEpisodeItem> fallback = buildDeterministicFallback(episodes, topics, history);
            postRecommendationStateIfCurrent(token, new RecommendationUiState.Error(
                    formatAiError(e),
                    fallback
            ));
        }
    }

    private void postRecommendationStateIfCurrent(long token, @NonNull RecommendationUiState state) {
        mainHandler.post(() -> {
            if (activeRecommendationToken.get() == token) {
                recommendationState.setValue(state);
            }
        });
    }

    @NonNull
    private List<RecommendedEpisodeItem> buildDeterministicFallback(
            @NonNull List<Episode> episodes,
            @NonNull Set<String> topics,
            @NonNull List<ListeningHistory> history
    ) {
        Set<Long> historyIds = new HashSet<>();
        for (ListeningHistory item : history) {
            historyIds.add(item.episodeId);
        }
        List<Episode> sorted = new ArrayList<>(episodes);
        Collections.sort(sorted, (a, b) -> {
            int scoreA = computeLocalScore(a, topics, historyIds);
            int scoreB = computeLocalScore(b, topics, historyIds);
            return Integer.compare(scoreB, scoreA);
        });

        List<RecommendedEpisodeItem> items = new ArrayList<>(sorted.size());
        for (Episode ep : sorted) {
            items.add(new RecommendedEpisodeItem(
                    ep,
                    "Classé localement selon vos thèmes (" + ep.category + ").",
                    false
            ));
        }
        return items;
    }

    private int computeLocalScore(
            @NonNull Episode ep,
            @NonNull Set<String> topics,
            @NonNull Set<Long> historyIds
    ) {
        int score = 0;
        for (String t : topics) {
            if (containsIgnoreCase(ep.category, t)
                    || containsIgnoreCase(ep.tags, t)
                    || ("Histoire".equals(t) && containsIgnoreCase(ep.tags, "Histoire"))) {
                score += 10;
                break;
            }
        }
        if (historyIds.contains(ep.id)) {
            score += 3;
        }
        return score;
    }

    // --- Actions onglets, filtres et profil ---

    public void setTab(@NonNull DiscoverTab tab) {
        currentTab.setValue(tab);
    }

    public void setSearchQuery(@NonNull String query) {
        searchQuery.setValue(query);
    }

    public void setCategory(@NonNull String category) {
        selectedCategory.setValue(category);
    }

    public void setCatalogSearchQuery(@NonNull String query) {
        catalogSearchQuery.setValue(query);
    }

    public void setCatalogCategory(@NonNull String category) {
        catalogSelectedCategory.setValue(category);
    }

    /**
     * Sauvegarde immédiatement la position du lecteur audio courant (ex. lors d'onStop).
     */
    public void savePlaybackProgressNow() {
        playbackManager.saveCurrentProgress();
    }

    /**
     * Valide et met à jour le nom affiché du profil utilisateur dans Room.
     */
    public void updateUserName(@NonNull String newName) {
        if (InputValidator.validateProfileName(newName) != null) {
            return;
        }
        ioExecutor.execute(() -> preferencesRepository.updateUserName(newName));
    }

    /**
     * Efface l'historique d'écoute dans Room et actualise les recommandations.
     */
    public void clearListeningHistory() {
        ioExecutor.execute(() -> {
            repository.clearListeningHistory();
            mainHandler.post(this::refreshRecommendations);
        });
    }

    /**
     * Ajoute ou retire un thème dans les préférences utilisateur persistées dans Room.
     */
    public void togglePreferredTopic(@NonNull String topic) {
        ioExecutor.execute(() -> preferencesRepository.toggleTopic(topic));
    }

    // --- Chat IA contextuel d'un épisode ---

    public void openEpisodeChat(@NonNull Episode episode) {
        chatError.setValue(null);
        chatEpisode.setValue(episode);
    }

    public void closeEpisodeChat() {
        chatEpisode.setValue(null);
    }

    public void clearEpisodeChat() {
        Episode ep = chatEpisode.getValue();
        if (ep == null) {
            return;
        }
        cancelActiveChatRequest();
        aiService.resetEpisodeChat(ep.id);
        isChatLoading.setValue(false);
        chatError.setValue(null);

        Map<Long, List<AiChatMessage>> currentMap = nonNullChatMap();
        Map<Long, List<AiChatMessage>> updatedMap = new HashMap<>(currentMap);
        updatedMap.remove(ep.id);
        chatMessagesByEpisode.setValue(updatedMap);
    }

    public void retryLastChatMessage() {
        if (lastUserQuestion != null) {
            sendChatMessage(lastUserQuestion);
        }
    }

    /**
     * Valide la question, vérifie la connectivité réseau puis diffuse la réponse de l'assistant IA.
     */
    public void sendChatMessage(@NonNull String question) {
        final Episode episode = chatEpisode.getValue();
        if (episode == null) {
            return;
        }
        String validationError = InputValidator.validateChatQuestion(question);
        if (validationError != null) {
            chatError.setValue(validationError);
            return;
        }

        final String trimmed = question.trim();
        lastUserQuestion = trimmed;

        if (!InputValidator.isNetworkAvailable(getApplication())) {
            chatError.setValue("Aucune connexion réseau détectée. Vérifiez votre accès Internet puis réessayez.");
            return;
        }

        cancelActiveChatRequest();
        final long requestToken = activeChatRequestToken.incrementAndGet();
        chatError.setValue(null);

        // Nettoyer un éventuel dernier message utilisateur resté sans réponse suite à une erreur précédente
        Map<Long, List<AiChatMessage>> currentMap = nonNullChatMap();
        List<AiChatMessage> existing = currentMap.get(episode.id);
        List<AiChatMessage> priorMessages = new ArrayList<>();
        if (existing != null) {
            for (AiChatMessage msg : existing) {
                if (!(msg.isStreaming && msg.text.trim().isEmpty())) {
                    priorMessages.add(msg);
                }
            }
        }
        if (!priorMessages.isEmpty() && priorMessages.get(priorMessages.size() - 1).isUser) {
            priorMessages.remove(priorMessages.size() - 1);
        }

        AiChatMessage userMsg = new AiChatMessage(
                UUID.randomUUID().toString(),
                true,
                trimmed,
                false
        );
        final String assistantMsgId = UUID.randomUUID().toString();
        List<AiChatMessage> updatedList = new ArrayList<>(priorMessages);
        updatedList.add(userMsg);
        updatedList.add(new AiChatMessage(assistantMsgId, false, "", true));

        Map<Long, List<AiChatMessage>> nextMap = new HashMap<>(currentMap);
        nextMap.put(episode.id, Collections.unmodifiableList(updatedList));
        chatMessagesByEpisode.setValue(nextMap);
        isChatLoading.setValue(true);

        final List<AiChatMessage> frozenPrior = Collections.unmodifiableList(priorMessages);
        final Episode playingEp = playbackManager.getCurrentEpisode().getValue();
        final Integer currentPos = (playingEp != null && playingEp.id == episode.id)
                ? playbackManager.getCurrentPositionSeconds().getValue()
                : null;

        ioExecutor.execute(() -> {
            if (activeChatRequestToken.get() != requestToken) {
                return;
            }
            List<VisualResource> visuals = repository.getVisualsForEpisodeSync(episode.id);
            List<TranscriptSegment> transcript = EpisodeTranscriptSeed.getForEpisode(episode.id);

            EpisodeAiService.AiCancellable cancellable = aiService.streamEpisodeChat(
                    episode,
                    visuals,
                    transcript,
                    currentPos,
                    frozenPrior,
                    trimmed,
                    new EpisodeAiService.ChatStreamCallback() {
                        @Override
                        public void onChunk(@NonNull String accumulatedText) {
                            mainHandler.post(() -> {
                                if (activeChatRequestToken.get() == requestToken) {
                                    updateAssistantMessage(episode.id, assistantMsgId, accumulatedText, true);
                                }
                            });
                        }

                        @Override
                        public void onComplete(@NonNull String finalText) {
                            mainHandler.post(() -> {
                                if (activeChatRequestToken.get() == requestToken) {
                                    updateAssistantMessage(episode.id, assistantMsgId, finalText, false);
                                    isChatLoading.setValue(false);
                                }
                            });
                        }

                        @Override
                        public void onError(@NonNull Exception error) {
                            Log.e(TAG, "Échec du chat contextuel IA", error);
                            mainHandler.post(() -> {
                                if (activeChatRequestToken.get() == requestToken) {
                                    removePlaceholderMessage(episode.id, assistantMsgId);
                                    isChatLoading.setValue(false);
                                    chatError.setValue(formatAiError(error));
                                }
                            });
                        }
                    }
            );
            activeChatCancellable = cancellable;
        });
    }

    private void cancelActiveChatRequest() {
        activeChatRequestToken.incrementAndGet();
        if (activeChatCancellable != null) {
            activeChatCancellable.cancel();
            activeChatCancellable = null;
        }
    }

    @NonNull
    private String formatAiError(@NonNull Exception e) {
        String raw = e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "";
        if (e instanceof UnknownHostException
                || e instanceof ConnectException
                || e instanceof SocketTimeoutException
                || containsIgnoreCase(raw, "network")
                || containsIgnoreCase(raw, "Unable to resolve host")
                || containsIgnoreCase(raw, "Failed to connect")) {
            return "Connexion réseau indisponible. Vérifiez votre accès Internet puis réessayez.";
        }
        if (e instanceof TimeoutException
                || containsIgnoreCase(raw, "timeout")
                || containsIgnoreCase(raw, "expiré")) {
            return "Délai dépassé (60 s). Vérifiez votre connexion Internet et réessayez.";
        }
        if (containsIgnoreCase(raw, "réponse vide")
                || containsIgnoreCase(raw, "empty response")) {
            return "L'assistant IA a renvoyé une réponse vide. Réessayez ou reformulez votre question.";
        }
        if (raw.contains("403")
                || containsIgnoreCase(raw, "App Check")
                || containsIgnoreCase(raw, "attestation")
                || containsIgnoreCase(raw, "PERMISSION_DENIED")) {
            return "Erreur 403 (App Check / configuration Firebase). Vérifiez app/google-services.json et le jeton debug dans la console Firebase.";
        }
        if (containsIgnoreCase(raw, "FirebaseApp")
                || containsIgnoreCase(raw, "API key")
                || containsIgnoreCase(raw, "google-services")
                || containsIgnoreCase(raw, "not initialized")) {
            return "Service IA non configuré (ajoutez app/google-services.json depuis google-services.json.example).";
        }
        if (!raw.trim().isEmpty()) {
            return "Erreur de l'assistant IA : " + raw;
        }
        return "Impossible d'obtenir une réponse de l'IA pour le moment.";
    }

    private void updateAssistantMessage(
            long episodeId,
            @NonNull String messageId,
            @NonNull String text,
            boolean isStreaming
    ) {
        Map<Long, List<AiChatMessage>> currentMap = nonNullChatMap();
        List<AiChatMessage> existing = currentMap.get(episodeId);
        if (existing == null) {
            return;
        }
        List<AiChatMessage> updated = new ArrayList<>(existing.size());
        for (AiChatMessage msg : existing) {
            if (msg.id.equals(messageId)) {
                updated.add(msg.copyWith(text, isStreaming));
            } else {
                updated.add(msg);
            }
        }
        Map<Long, List<AiChatMessage>> nextMap = new HashMap<>(currentMap);
        nextMap.put(episodeId, Collections.unmodifiableList(updated));
        chatMessagesByEpisode.setValue(nextMap);
    }

    private void removePlaceholderMessage(long episodeId, @NonNull String messageId) {
        Map<Long, List<AiChatMessage>> currentMap = nonNullChatMap();
        List<AiChatMessage> existing = currentMap.get(episodeId);
        if (existing == null) {
            return;
        }
        List<AiChatMessage> updated = new ArrayList<>();
        for (AiChatMessage msg : existing) {
            if (msg.id.equals(messageId) && msg.text.trim().isEmpty()) {
                continue;
            }
            if (msg.id.equals(messageId)) {
                updated.add(msg.copyWith(msg.text, false));
            } else {
                updated.add(msg);
            }
        }
        Map<Long, List<AiChatMessage>> nextMap = new HashMap<>(currentMap);
        nextMap.put(episodeId, Collections.unmodifiableList(updated));
        chatMessagesByEpisode.setValue(nextMap);
    }

    @NonNull
    public List<TranscriptSegment> getTranscriptForEpisode(long episodeId) {
        return EpisodeTranscriptSeed.getForEpisode(episodeId);
    }

    // --- Navigation & Lecture audio-visuelle ---

    public void navigateToDetail(long episodeId) {
        pushScreen(new Screen.EpisodeDetail(episodeId));
    }

    public void navigateToPlayer(long episodeId) {
        pushScreen(new Screen.Player(episodeId));
    }

    public void navigateToGallery(long episodeId, @Nullable Long initialVisualId) {
        pushScreen(new Screen.Gallery(episodeId, initialVisualId));
    }

    public void navigateToGallery(long episodeId) {
        navigateToGallery(episodeId, null);
    }

    public void pushScreen(@NonNull Screen screen) {
        screenStack.add(screen);
        currentScreen.setValue(screen);
    }

    public boolean navigateBack() {
        if (screenStack.size() > 1) {
            screenStack.remove(screenStack.size() - 1);
            currentScreen.setValue(screenStack.get(screenStack.size() - 1));
            return true;
        }
        return false;
    }

    public void ensureEpisodeLoadedForPlayer(long episodeId) {
        Episode currentPlaying = playbackManager.getCurrentEpisode().getValue();
        if (currentPlaying != null && currentPlaying.id == episodeId) {
            return;
        }
        ioExecutor.execute(() -> {
            Episode ep = findEpisodeInCache(episodeId);
            if (ep == null) {
                ep = repository.getEpisodeByIdSync(episodeId);
            }
            if (ep == null) {
                return;
            }
            final Episode target = ep;
            final List<VisualResource> visuals = repository.getVisualsForEpisodeSync(target.id);
            PlaybackProgress progress = repository.getProgressSync(target.id);
            final int savedProgress = progress != null ? progress.position_seconds : 0;
            mainHandler.post(() -> playbackManager.playEpisode(target, visuals, savedProgress, false));
        });
    }

    public void playEpisode(@NonNull Episode episode, boolean startFromSaved) {
        ioExecutor.execute(() -> {
            repository.recordListening(episode.id);
            final List<VisualResource> visuals = repository.getVisualsForEpisodeSync(episode.id);
            final int savedProgress;
            if (startFromSaved) {
                PlaybackProgress progress = repository.getProgressSync(episode.id);
                savedProgress = progress != null ? progress.position_seconds : 0;
            } else {
                savedProgress = 0;
            }
            mainHandler.post(() -> {
                playbackManager.playEpisode(episode, visuals, savedProgress, true);
                navigateToPlayer(episode.id);
            });
        });
    }

    public void playEpisode(@NonNull Episode episode) {
        playEpisode(episode, true);
    }

    public void jumpToVisualTimestamp(@NonNull VisualResource visual) {
        Episode currentPlaying = playbackManager.getCurrentEpisode().getValue();
        if (currentPlaying == null || currentPlaying.id != visual.episode_id) {
            ioExecutor.execute(() -> {
                Episode ep = findEpisodeInCache(visual.episode_id);
                if (ep == null) {
                    ep = repository.getEpisodeByIdSync(visual.episode_id);
                }
                if (ep != null) {
                    repository.recordListening(ep.id);
                    final Episode target = ep;
                    final List<VisualResource> visuals = repository.getVisualsForEpisodeSync(target.id);
                    mainHandler.post(() -> {
                        playbackManager.playEpisode(target, visuals, visual.timestamp, true);
                        navigateToPlayer(target.id);
                    });
                }
            });
            return;
        }

        playbackManager.seekToSeconds(visual.timestamp);
        Screen screen = currentScreen.getValue();
        if (screen instanceof Screen.Gallery || screen instanceof Screen.EpisodeDetail) {
            navigateToPlayer(visual.episode_id);
        }
    }

    /**
     * Bascule l'état favori d'un épisode dans Room (SQLite).
     */
    public void toggleFavorite(long episodeId) {
        ioExecutor.execute(() -> repository.toggleFavorite(episodeId));
    }

    /**
     * Ouvre ou ferme la boîte de dialogue d'inspection d'un visuel.
     */
    public void inspectVisual(@Nullable VisualResource visual) {
        inspectedVisual.setValue(visual);
    }

    @Nullable
    private Episode findEpisodeInCache(long episodeId) {
        for (Episode ep : nonNullList(allEpisodes.getValue())) {
            if (ep.id == episodeId) {
                return ep;
            }
        }
        return null;
    }

    @NonNull
    private static <T> List<T> nonNullList(@Nullable List<T> list) {
        return list != null ? list : Collections.emptyList();
    }

    @NonNull
    private Map<Long, List<AiChatMessage>> nonNullChatMap() {
        Map<Long, List<AiChatMessage>> map = chatMessagesByEpisode.getValue();
        return map != null ? map : Collections.emptyMap();
    }

    @NonNull
    private static Map<Long, Episode> mapById(@NonNull List<Episode> episodes) {
        Map<Long, Episode> map = new LinkedHashMap<>(episodes.size());
        for (Episode ep : episodes) {
            map.put(ep.id, ep);
        }
        return map;
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        cancelActiveChatRequest();
        if (recommendationFuture != null) {
            recommendationFuture.cancel(true);
        }
        recommendationTrigger.removeObserver(recommendationTriggerObserver);
        progressMap.removeObserver(progressKeepAliveObserver);
        playbackManager.release();
        ioExecutor.shutdownNow();
    }
}
