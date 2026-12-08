package com.example.utils;

import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.data.model.Episode;
import com.example.data.model.ListeningHistory;
import com.example.data.model.TranscriptSegment;
import com.example.data.model.VisualResource;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.ChatFutures;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.ai.type.Schema;
import com.google.firebase.ai.type.ThinkingConfig;
import com.google.firebase.ai.type.ThinkingLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;
import org.reactivestreams.Publisher;
import org.reactivestreams.Subscriber;
import org.reactivestreams.Subscription;

/**
 * Service d'intelligence artificielle basé sur Firebase AI Logic (API Java avec ListenableFuture
 * et Publisher Reactive Streams) gérant le mini-chat contextuel par épisode et les recommandations.
 * Initialisé paresseusement afin de démarrer même en l'absence de {@code google-services.json}.
 */
public class EpisodeAiService {

    private static final String TAG = "EpisodeAiService";
    private static final String MODEL_NAME = "gemini-3.8-flash";
    private static final long AI_TIMEOUT_MS = 60_000L;

    /**
     * Jeton d'annulation retourné au ViewModel pour interrompre une requête de chat en cours.
     */
    public interface AiCancellable {
        void cancel();
    }

    /**
     * Rappels de diffusion progressive d'une réponse du mini-chat IA.
     */
    public interface ChatStreamCallback {
        void onChunk(@NonNull String accumulatedText);

        void onComplete(@NonNull String finalText);

        void onError(@NonNull Exception error);
    }

    private static final class CachedEpisodeChat {
        final ChatFutures chatFutures;
        final int expectedHistorySize;

        CachedEpisodeChat(@NonNull ChatFutures chatFutures, int expectedHistorySize) {
            this.chatFutures = chatFutures;
            this.expectedHistorySize = expectedHistorySize;
        }
    }

    private final ConcurrentHashMap<Long, CachedEpisodeChat> chatSessions = new ConcurrentHashMap<>();
    private final ScheduledExecutorService timeoutScheduler = Executors.newSingleThreadScheduledExecutor();
    @Nullable
    private volatile GenerativeModelFutures recommendationModelFutures;

    /**
     * Réinitialise la session de discussion mémorisée pour un épisode donné.
     */
    public void resetEpisodeChat(long episodeId) {
        chatSessions.remove(episodeId);
    }

    @NonNull
    private GenerativeModelFutures getRecommendationModel() {
        GenerativeModelFutures existing = recommendationModelFutures;
        if (existing != null) {
            return existing;
        }
        synchronized (this) {
            if (recommendationModelFutures == null) {
                Map<String, Schema> itemProps = new HashMap<>();
                itemProps.put("episodeId", Schema.numLong(
                        "L'identifiant numérique exact de l'épisode."));
                itemProps.put("reason", Schema.str(
                        "Courte justification personnalisée en français (max 110 caractères) reliant l'épisode aux préférences et à l'historique."));

                Map<String, Schema> rootProps = new HashMap<>();
                rootProps.put("headline", Schema.str(
                        "Une courte phrase d'accroche personnalisée en français (max 80 caractères) résumant la sélection pour l'utilisateur."));
                rootProps.put("rankedEpisodes", Schema.array(
                        Schema.obj(itemProps),
                        "Tous les épisodes du catalogue classés du plus pertinent au moins pertinent."));

                Schema schema = Schema.obj(rootProps);

                ThinkingConfig thinkingConfig = new ThinkingConfig.Builder()
                        .setThinkingLevel(ThinkingLevel.LOW)
                        .build();

                GenerationConfig config = new GenerationConfig.Builder()
                        .setResponseMimeType("application/json")
                        .setResponseSchema(schema)
                        .setMaxOutputTokens(4096)
                        .setThinkingConfig(thinkingConfig)
                        .build();

                GenerativeModel model = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                        .generativeModel(MODEL_NAME, config);
                recommendationModelFutures = GenerativeModelFutures.from(model);
            }
            return recommendationModelFutures;
        }
    }

    /**
     * Diffuse la réponse de l'assistant IA en tenant compte des visuels, de la transcription
     * et de la position d'écoute actuelle de l'épisode.
     */
    @NonNull
    public AiCancellable streamEpisodeChat(
            @NonNull Episode episode,
            @NonNull List<VisualResource> visuals,
            @NonNull List<TranscriptSegment> transcript,
            @Nullable Integer currentPositionSeconds,
            @NonNull List<AiChatMessage> priorMessages,
            @NonNull String userQuestion,
            @NonNull ChatStreamCallback callback
    ) {
        // Garantir une alternance stricte user / model se terminant par model
        List<Content> sanitizedHistory = new ArrayList<>();
        String expectedRole = "user";
        for (AiChatMessage msg : priorMessages) {
            if (msg.isStreaming || msg.text.trim().isEmpty()) {
                continue;
            }
            String role = msg.isUser ? "user" : "model";
            if (role.equals(expectedRole)) {
                Content content = new Content.Builder()
                        .setRole(role)
                        .addText(msg.text)
                        .build();
                sanitizedHistory.add(content);
                expectedRole = "user".equals(role) ? "model" : "user";
            }
        }
        if (!sanitizedHistory.isEmpty() && "model".equals(expectedRole)) {
            sanitizedHistory.remove(sanitizedHistory.size() - 1);
        }

        final AtomicBoolean cancelled = new AtomicBoolean(false);
        final AtomicBoolean finished = new AtomicBoolean(false);
        final AtomicReference<Subscription> subscriptionRef = new AtomicReference<>(null);
        final AtomicReference<ScheduledFuture<?>> timeoutRef = new AtomicReference<>(null);

        try {
            CachedEpisodeChat cached = chatSessions.get(episode.id);
            final ChatFutures chatFutures;
            if (cached != null && cached.expectedHistorySize == sanitizedHistory.size()) {
                chatFutures = cached.chatFutures;
            } else {
                String groundingContext = buildGroundingContext(episode, visuals, transcript);
                Content systemInstruction = new Content.Builder()
                        .addText(groundingContext)
                        .build();
                GenerationConfig chatConfig = new GenerationConfig.Builder()
                        .setThinkingConfig(new ThinkingConfig.Builder()
                                .setThinkingLevel(ThinkingLevel.LOW)
                                .build())
                        .build();
                GenerativeModel episodeChatModel = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                        .generativeModel(MODEL_NAME, chatConfig, null, null, null, systemInstruction);
                chatFutures = GenerativeModelFutures.from(episodeChatModel).startChat(sanitizedHistory);
                chatSessions.put(episode.id, new CachedEpisodeChat(chatFutures, sanitizedHistory.size()));
            }

            final String contextualQuestion;
            if (currentPositionSeconds != null && currentPositionSeconds > 0) {
                contextualQuestion = "[Position d'écoute actuelle : " + currentPositionSeconds + "s]\n" + userQuestion;
            } else {
                contextualQuestion = userQuestion;
            }
            final Content promptContent = new Content.Builder()
                    .setRole("user")
                    .addText(contextualQuestion)
                    .build();

            // Délai maximal de 60 secondes conforme aux exigences
            ScheduledFuture<?> timeoutTask = timeoutScheduler.schedule(() -> {
                if (finished.compareAndSet(false, true)) {
                    Subscription sub = subscriptionRef.get();
                    if (sub != null) {
                        sub.cancel();
                    }
                    chatSessions.remove(episode.id);
                    callback.onError(new TimeoutException("Délai dépassé (60 s)."));
                }
            }, AI_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            timeoutRef.set(timeoutTask);

            final StringBuilder buffer = new StringBuilder();
            Publisher<GenerateContentResponse> streamPublisher = chatFutures.sendMessageStream(promptContent);

            streamPublisher.subscribe(new Subscriber<GenerateContentResponse>() {
                @Override
                public void onSubscribe(Subscription s) {
                    subscriptionRef.set(s);
                    if (cancelled.get() || finished.get()) {
                        s.cancel();
                        return;
                    }
                    s.request(Long.MAX_VALUE);
                }

                @Override
                public void onNext(GenerateContentResponse chunk) {
                    if (cancelled.get() || finished.get()) {
                        return;
                    }
                    String piece = chunk != null ? chunk.getText() : null;
                    if (piece != null && !piece.isEmpty()) {
                        buffer.append(piece);
                        callback.onChunk(buffer.toString());
                    }
                }

                @Override
                public void onError(Throwable t) {
                    ScheduledFuture<?> task = timeoutRef.get();
                    if (task != null) {
                        task.cancel(false);
                    }
                    if (cancelled.get() || !finished.compareAndSet(false, true)) {
                        return;
                    }
                    chatSessions.remove(episode.id);
                    Exception ex = t instanceof Exception
                            ? (Exception) t
                            : new RuntimeException(t != null ? t.getMessage() : "Erreur IA inconnue", t);
                    callback.onError(ex);
                }

                @Override
                public void onComplete() {
                    ScheduledFuture<?> task = timeoutRef.get();
                    if (task != null) {
                        task.cancel(false);
                    }
                    if (cancelled.get()) {
                        return;
                    }
                    if (buffer.toString().trim().isEmpty()) {
                        // Repli non-streamé si le flux s'est terminé sans texte
                        try {
                            GenerateContentResponse fallbackResponse = chatFutures
                                    .sendMessage(promptContent)
                                    .get(15_000L, TimeUnit.MILLISECONDS);
                            String fallbackText = fallbackResponse != null ? fallbackResponse.getText() : null;
                            if (fallbackText != null && !fallbackText.trim().isEmpty()) {
                                if (finished.compareAndSet(false, true)) {
                                    chatSessions.put(episode.id, new CachedEpisodeChat(
                                            chatFutures, sanitizedHistory.size() + 2));
                                    callback.onComplete(fallbackText);
                                }
                                return;
                            }
                        } catch (Exception fallbackError) {
                            if (finished.compareAndSet(false, true)) {
                                chatSessions.remove(episode.id);
                                callback.onError(fallbackError);
                            }
                            return;
                        }
                        if (finished.compareAndSet(false, true)) {
                            chatSessions.remove(episode.id);
                            callback.onError(new IllegalStateException("Le modèle IA a renvoyé une réponse vide."));
                        }
                        return;
                    }
                    if (finished.compareAndSet(false, true)) {
                        chatSessions.put(episode.id, new CachedEpisodeChat(
                                chatFutures, sanitizedHistory.size() + 2));
                        callback.onComplete(buffer.toString());
                    }
                }
            });
        } catch (Exception e) {
            ScheduledFuture<?> task = timeoutRef.get();
            if (task != null) {
                task.cancel(false);
            }
            chatSessions.remove(episode.id);
            if (finished.compareAndSet(false, true)) {
                callback.onError(e);
            }
        }

        return () -> {
            cancelled.set(true);
            finished.set(true);
            ScheduledFuture<?> task = timeoutRef.get();
            if (task != null) {
                task.cancel(false);
            }
            Subscription sub = subscriptionRef.get();
            if (sub != null) {
                sub.cancel();
            }
        };
    }

    /**
     * Classe les épisodes du catalogue selon les préférences, l'historique d'écoute et les favoris.
     */
    @NonNull
    public RecommendationBatch generateRecommendations(
            @NonNull List<Episode> episodes,
            @NonNull Set<String> preferredTopics,
            @NonNull List<ListeningHistory> listeningHistory,
            @NonNull Set<Long> favoriteIds,
            @NonNull Map<Long, Integer> progressMap
    ) throws Exception {
        if (episodes.isEmpty()) {
            return new RecommendationBatch("Catalogue vide", Collections.emptyList());
        }

        Map<Long, Episode> episodesById = new HashMap<>(episodes.size());
        for (Episode ep : episodes) {
            episodesById.put(ep.id, ep);
        }

        String prompt = buildRecommendationPrompt(
                episodes, preferredTopics, listeningHistory, favoriteIds, progressMap, episodesById);

        Content content = new Content.Builder().addText(prompt).build();
        try {
            ListenableFuture<GenerateContentResponse> future = getRecommendationModel().generateContent(content);
            GenerateContentResponse response = future.get(AI_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            String rawJson = response != null ? response.getText() : null;
            if (rawJson == null || rawJson.trim().isEmpty()) {
                throw new IllegalStateException("Réponse vide du service de recommandation IA.");
            }

            JSONObject json = new JSONObject(rawJson);
            String headline = json.optString("headline", "Sélection adaptée à vos préférences");
            JSONArray array = json.getJSONArray("rankedEpisodes");
            List<RecommendedEpisodeScore> parsed = new ArrayList<>();
            Set<Long> seenIds = new HashSet<>();

            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                long id = item.getLong("episodeId");
                String reason = item.optString("reason", "Correspond à vos centres d'intérêt.");
                if (episodesById.containsKey(id) && seenIds.add(id)) {
                    parsed.add(new RecommendedEpisodeScore(id, reason));
                }
            }

            // Garantir que chaque épisode du catalogue apparaît dans le classement final
            for (Episode ep : episodes) {
                if (seenIds.add(ep.id)) {
                    parsed.add(new RecommendedEpisodeScore(
                            ep.id,
                            "À découvrir dans la catégorie " + ep.category + "."
                    ));
                }
            }

            return new RecommendationBatch(headline, parsed);
        } catch (TimeoutException e) {
            Log.e(TAG, "Expiration des recommandations IA", e);
            throw new IllegalStateException("La recommandation IA a expiré après 60s. Réessayez.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
        } catch (Exception e) {
            Log.e(TAG, "Échec de la génération des recommandations IA", e);
            throw e;
        }
    }

    @NonNull
    private static String buildGroundingContext(
            @NonNull Episode episode,
            @NonNull List<VisualResource> visuals,
            @NonNull List<TranscriptSegment> transcript
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Tu es l'assistant pédagogique de l'application de podcasts immersifs DISCOVER.\n");
        sb.append("Tu dois répondre UNIQUEMENT en français, de manière claire, accessible, rigoureuse et engageante.\n");
        sb.append("Appuie-toi directement sur le contenu ci-dessous de l'épisode en cours :\n\n");
        sb.append("ÉPISODE : ").append(episode.title).append("\n");
        sb.append("CATÉGORIE : ").append(episode.category)
                .append(" | SOURCE : ").append(episode.source)
                .append(" | NIVEAU : ").append(episode.level)
                .append(" | TAGS : ").append(episode.tags).append("\n");
        sb.append("DESCRIPTION : ").append(episode.description).append("\n\n");
        sb.append("VISUELS SYNCHRONISÉS DE L'ÉPISODE :\n");
        for (VisualResource v : visuals) {
            sb.append("- [").append(v.timestamp).append("s] ")
                    .append(v.title).append(" (").append(v.type).append(") : ")
                    .append(v.description).append(" | Source : ").append(v.source).append("\n");
        }
        sb.append("\nTRANSCRIPTION NARRATIVE DE L'ÉPISODE :\n");
        for (TranscriptSegment seg : transcript) {
            sb.append("- [").append(seg.startSeconds).append("s-").append(seg.endSeconds).append("s] ")
                    .append(seg.text).append("\n");
        }
        sb.append("\nConsigne : donne des explications simples, concrètes et structurées (3 à 6 phrases ou quelques puces claires), en citant si utile le moment ou le visuel correspondant.");
        return sb.toString();
    }

    @NonNull
    private static String buildRecommendationPrompt(
            @NonNull List<Episode> episodes,
            @NonNull Set<String> preferredTopics,
            @NonNull List<ListeningHistory> listeningHistory,
            @NonNull Set<Long> favoriteIds,
            @NonNull Map<Long, Integer> progressMap,
            @NonNull Map<Long, Episode> episodesById
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Tu es le moteur de recommandation intelligent de l'application de podcasts documentés DISCOVER.\n");
        sb.append("Classe TOUS les épisodes disponibles du plus pertinent au moins pertinent pour cet utilisateur.\n\n");
        sb.append("PRÉFÉRENCES DU PROFIL UTILISATEUR :\n");
        if (preferredTopics.isEmpty()) {
            sb.append("Découverte générale\n");
        } else {
            sb.append(String.join(", ", preferredTopics)).append("\n");
        }
        sb.append("\nHISTORIQUE D'ÉCOUTE RÉCENT (du plus récent au plus ancien) :\n");
        if (listeningHistory.isEmpty()) {
            sb.append("Aucun épisode encore lancé.\n");
        } else {
            int limit = Math.min(8, listeningHistory.size());
            for (int i = 0; i < limit; i++) {
                ListeningHistory h = listeningHistory.get(i);
                Episode ep = episodesById.get(h.episodeId);
                if (ep != null) {
                    Integer prog = progressMap.get(ep.id);
                    int progVal = prog != null ? prog : 0;
                    sb.append("- Épisode #").append(ep.id)
                            .append(" « ").append(ep.title).append(" » (")
                            .append(ep.category).append(", progression ")
                            .append(progVal).append("s/").append(ep.duration).append("s)\n");
                }
            }
        }
        sb.append("\nFAVORIS ACTUELS : ");
        if (favoriteIds.isEmpty()) {
            sb.append("Aucun");
        } else {
            boolean first = true;
            for (Long id : favoriteIds) {
                if (!first) sb.append(", ");
                sb.append(id);
                first = false;
            }
        }
        sb.append("\n\nCATALOGUE COMPLET À CLASSER :\n");
        for (Episode ep : episodes) {
            sb.append("- id=").append(ep.id)
                    .append(" | titre=\"").append(ep.title).append("\"")
                    .append(" | catégorie=").append(ep.category)
                    .append(" | niveau=").append(ep.level)
                    .append(" | tags=").append(ep.tags)
                    .append(" | description=\"").append(ep.description).append("\"\n");
        }
        sb.append("\nRègles de classement : privilégie les épisodes qui correspondent aux préférences du profil (Sciences, Histoire, NASA, Psychologie, Philosophie, Culture générale), tiens compte de l'historique d'écoute (épisodes commencés à poursuivre ou thèmes proches à découvrir) et rédige chaque 'reason' en français naturel et concis.");
        return sb.toString();
    }
}
