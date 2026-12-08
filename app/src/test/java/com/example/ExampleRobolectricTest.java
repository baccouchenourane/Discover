package com.example;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.test.core.app.ApplicationProvider;
import com.example.data.local.DiscoverDao;
import com.example.data.local.DiscoverDatabase;
import com.example.data.local.EpisodeTranscriptSeed;
import com.example.data.local.InitialDataSeed;
import com.example.data.model.Episode;
import com.example.data.model.ListeningHistory;
import com.example.data.model.PlaybackProgress;
import com.example.data.model.TranscriptSegment;
import com.example.data.model.UserProfile;
import com.example.data.model.VisualResource;
import com.example.data.repository.AuthRepository;
import com.example.data.repository.AuthResult;
import com.example.data.repository.AuthSessionState;
import com.example.data.repository.CachedAiRecommendations;
import com.example.data.repository.DiscoverRepository;
import com.example.data.repository.UserPreferencesRepository;
import com.example.utils.FormatUtils;
import com.example.utils.InputValidator;
import com.example.utils.PasswordHasher;
import com.example.utils.RecommendedEpisodeScore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

/**
 * Suite de tests unitaires et Robolectric en Java vérifiant :
 * - le catalogue initial et les ressources audio/visuelles ;
 * - les règles de synchronisation temporelle (RG3) et de transcription ;
 * - la validation des entrées et le hachage PBKDF2 ;
 * - la persistance SQLite Room (favoris, historique, progression, profil, authentification)
 *   et le cache 24 h des recommandations IA.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ExampleRobolectricTest {

    @Test
    public void readAppNameFromContext() {
        Context context = ApplicationProvider.getApplicationContext();
        String appName = context.getString(R.string.app_name);
        assertEquals("DISCOVER", appName);
    }

    @Test
    public void verifyInitialCatalogContainsRequiredCategoriesIncludingNasa() {
        Set<String> categories = new HashSet<>();
        for (Episode episode : InitialDataSeed.getEpisodes()) {
            categories.add(episode.category);
        }
        assertTrue(categories.contains("NASA"));
        assertTrue(categories.contains("Psychologie"));
        assertTrue(categories.contains("Sciences"));
        assertTrue(categories.contains("Philosophie"));
        assertTrue(categories.contains("Culture générale"));
    }

    @Test
    public void verifyRg3RuleVisualTimestampSelection() {
        List<VisualResource> ep1Visuals = new ArrayList<>();
        for (VisualResource visual : InitialDataSeed.getVisualResources()) {
            if (visual.episode_id == 1L) {
                ep1Visuals.add(visual);
            }
        }
        ep1Visuals.sort(Comparator.comparingInt(v -> v.timestamp));

        int firstTimestamp = ep1Visuals.get(0).timestamp;
        assertEquals(15, firstTimestamp);

        assertNull(findActiveVisualAt(ep1Visuals, 10));

        VisualResource activeAt50 = findActiveVisualAt(ep1Visuals, 50);
        assertNotNull(activeAt50);
        assertEquals(48, activeAt50.timestamp);
        assertEquals("L'Effet McGurk : Illusion Multisensorielle", activeAt50.title);
    }

    @Test
    public void verifyWelcomeToTheDarkSideSectionVisualsMatchPdfTimeline() {
        List<VisualResource> darkSideVisuals = new ArrayList<>();
        for (VisualResource visual : InitialDataSeed.getVisualResources()) {
            if (visual.episode_id == 6L) {
                darkSideVisuals.add(visual);
            }
        }
        darkSideVisuals.sort(Comparator.comparingInt(v -> v.timestamp));
        assertEquals(8, darkSideVisuals.size());

        assertNull(findVisualPathAt(darkSideVisuals, 15));
        assertEquals("vis_nasa_euclid_launch", findVisualPathAt(darkSideVisuals, 30));
        assertEquals("vis_nasa_dark_matter", findVisualPathAt(darkSideVisuals, 120));
        assertEquals("vis_nasa_cosmic_web", findVisualPathAt(darkSideVisuals, 210));
        assertEquals("vis_nasa_dark_energy", findVisualPathAt(darkSideVisuals, 300));
        assertEquals("vis_nasa_gravitational_lensing", findVisualPathAt(darkSideVisuals, 480));
        assertEquals("vis_nasa_supernova_1987a", findVisualPathAt(darkSideVisuals, 660));
        assertEquals("vis_nasa_roman_telescope", findVisualPathAt(darkSideVisuals, 840));
        assertEquals("vis_nasa_andromeda", findVisualPathAt(darkSideVisuals, 960));
    }

    @Test
    public void verifyEpisodeFieldsAndNasaPodcastsAreSeededCleanly() {
        List<Episode> episodes = InitialDataSeed.getEpisodes();
        assertEquals(6, episodes.size());

        List<String> allowedLevels = Arrays.asList("Découverte", "Intermédiaire", "Avancé");
        Episode voyager = null;
        Episode darkSide = null;

        for (Episode ep : episodes) {
            assertTrue(
                    "Level must be Découverte, Intermédiaire or Avancé: " + ep.level,
                    allowedLevels.contains(ep.level)
            );
            assertTrue("DurationMinutes must be > 0", ep.durationMinutes > 0);
            assertFalse("Tags must not be empty", ep.tags.trim().isEmpty());
            assertFalse("Category must not be empty", ep.category.trim().isEmpty());
            assertFalse("Source must not be empty", ep.source.trim().isEmpty());

            if (ep.id == 5L) {
                voyager = ep;
            } else if (ep.id == 6L) {
                darkSide = ep;
            }
        }

        assertNotNull(voyager);
        assertEquals("NASA", voyager.category);
        assertEquals("audio_voyager", voyager.audio_path);
        assertEquals("cover_nasa_voyager", voyager.cover_path);

        assertNotNull(darkSide);
        assertEquals("NASA", darkSide.category);
        assertEquals("audio_dark_side", darkSide.audio_path);
        assertEquals("cover_nasa_dark_side", darkSide.cover_path);
    }

    @Test
    public void verifyVisualResourceFieldsAndAndroidResourceResolution() {
        Context context = ApplicationProvider.getApplicationContext();
        List<VisualResource> visuals = InitialDataSeed.getVisualResources();
        assertEquals(34, visuals.size());

        int fallbackAudioId = context.getResources()
                .getIdentifier("audio_psychology", "raw", context.getPackageName());
        assertNotEquals("Missing fallback raw audio resource audio_psychology", 0, fallbackAudioId);

        for (Episode ep : InitialDataSeed.getEpisodes()) {
            int rawId = context.getResources()
                    .getIdentifier(ep.audio_path, "raw", context.getPackageName());
            if (ep.id <= 4L) {
                assertNotEquals("Missing raw audio resource " + ep.audio_path, 0, rawId);
            } else {
                assertTrue(
                        "Audio resource or fallback must exist for " + ep.audio_path,
                        rawId != 0 || fallbackAudioId != 0
                );
            }
            int coverId = context.getResources()
                    .getIdentifier(ep.cover_path, "drawable", context.getPackageName());
            assertNotEquals("Missing cover drawable " + ep.cover_path, 0, coverId);
        }

        for (VisualResource visual : visuals) {
            if (visual.episode_id <= 4L) {
                assertEquals("Image provisoire", visual.credit);
                assertEquals("N/A", visual.license);
            } else {
                assertFalse("NASA visual credit must be present", visual.credit.trim().isEmpty());
                assertFalse("NASA visual sourceUrl must be present", visual.sourceUrl.trim().isEmpty());
            }
            int drawableId = context.getResources()
                    .getIdentifier(visual.file_path, "drawable", context.getPackageName());
            assertNotEquals("Missing visual drawable " + visual.file_path, 0, drawableId);
        }
    }

    @Test
    public void verifySynchronizedTranscriptsCoverFullDurationOfAllEpisodes() {
        for (Episode ep : InitialDataSeed.getEpisodes()) {
            List<TranscriptSegment> segments = EpisodeTranscriptSeed.getForEpisode(ep.id);
            assertFalse("Episode " + ep.id + " must have transcript segments", segments.isEmpty());
            assertEquals(0, segments.get(0).startSeconds);
            assertEquals(ep.duration, segments.get(segments.size() - 1).endSeconds);
            for (int i = 0; i < segments.size() - 1; i++) {
                assertEquals(segments.get(i).endSeconds, segments.get(i + 1).startSeconds);
            }
        }
    }

    @Test
    public void verifyAvailableProfilePreferenceTopicsMatchSpecification() {
        List<String> topics = UserPreferencesRepository.AVAILABLE_TOPICS;
        assertTrue(topics.contains("NASA"));
        assertTrue(topics.contains("Sciences"));
        assertTrue(topics.contains("Histoire"));
        assertTrue(topics.contains("IA"));
        assertTrue(topics.contains("Psychologie"));
        assertTrue(topics.contains("Philosophie"));
    }

    @Test
    public void verify24hAiRecommendationsCacheValidationAndPersistence() {
        Context context = ApplicationProvider.getApplicationContext();
        UserPreferencesRepository prefsRepo = new UserPreferencesRepository(context);
        long now = 1_700_000_000_000L;
        String signature = "1,2,3|NASA,Sciences|1";
        List<RecommendedEpisodeScore> ranked = Arrays.asList(
                new RecommendedEpisodeScore(1L, "Correspond à votre écoute récente."),
                new RecommendedEpisodeScore(2L, "Dans vos thèmes favoris.")
        );

        prefsRepo.saveCachedRecommendations(signature, "Sélection du jour", ranked, now);

        CachedAiRecommendations loaded = prefsRepo.getCachedRecommendations();
        assertNotNull(loaded);
        assertEquals("Sélection du jour", loaded.headline);
        assertEquals(2, loaded.ranked.size());
        assertTrue(prefsRepo.isRecommendationCacheValid(loaded, signature, now + 60_000L));
        assertFalse(prefsRepo.isRecommendationCacheValid(
                loaded,
                signature,
                now + UserPreferencesRepository.RECOMMENDATIONS_CACHE_TTL_MS + 1L
        ));
        assertFalse(prefsRepo.isRecommendationCacheValid(loaded, "1,2,3|IA|1", now + 60_000L));
    }

    @Test
    public void verifyResolveDrawableIdCacheReturnsConsistentResourceIds() {
        Context context = ApplicationProvider.getApplicationContext();
        int first = FormatUtils.resolveDrawableId(context, "cover_nasa_voyager");
        int second = FormatUtils.resolveDrawableId(context, "cover_nasa_voyager");
        assertNotEquals(0, first);
        assertEquals(first, second);
    }

    @Test
    public void verifyInputValidatorHandlesInvalidAndValidUserInputs() {
        // Profil : champs vides, trop courts, trop longs, caractères interdits
        assertNotNull(InputValidator.validateProfileName(""));
        assertNotNull(InputValidator.validateProfileName("   "));
        assertNotNull(InputValidator.validateProfileName("A"));
        assertNotNull(InputValidator.validateProfileName("12345"));
        assertNotNull(InputValidator.validateProfileName("Nourane@2026"));
        assertNotNull(InputValidator.validateProfileName("A".repeat(41)));

        // Profil valide (accents, espaces, tirets, apostrophes, ou identifiant avec chiffre)
        assertNull(InputValidator.validateProfileName("Nourane Baccouche"));
        assertNull(InputValidator.validateProfileName("Jean-Luc O'Connor"));
        assertNull(InputValidator.validateProfileName("Nourane TP6"));

        // Chat IA : question vide ou trop longue
        assertNotNull(InputValidator.validateChatQuestion(""));
        assertNotNull(InputValidator.validateChatQuestion("   "));
        assertNotNull(InputValidator.validateChatQuestion("x".repeat(501)));
        assertNull(InputValidator.validateChatQuestion("Explique l'effet McGurk"));

        // Recherche : normalisation
        assertEquals("euclid", InputValidator.normalizeSearchQuery("  euclid  "));
    }

    @Test
    public void verifyRoomSqlitePersistsFavoritesHistoryProgressPreferencesAndProfile() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        DiscoverDatabase db = DiscoverDatabase.getDatabase(context);
        DiscoverDao dao = db.discoverDao();
        DiscoverRepository repo = new DiscoverRepository(dao);
        UserPreferencesRepository prefsRepo = new UserPreferencesRepository(context);

        runOnWorker(() -> {
            repo.ensureDataSeeded();

            // 1. Favoris
            repo.toggleFavorite(6L);
            List<Long> favIds = dao.getFavoriteEpisodeIdsSync();
            assertTrue("L'épisode 6 doit être persisté dans favorites", favIds.contains(6L));

            // 2. Historique d'écoute + progression
            repo.recordListening(6L, 1_700_000_123L);
            repo.saveProgress(6L, 245);
            PlaybackProgress savedProgress = repo.getProgressSync(6L);
            assertNotNull(savedProgress);
            assertEquals(245, savedProgress.position_seconds);

            List<ListeningHistory> history = dao.getAllListeningHistorySync();
            boolean hasEp6 = false;
            for (ListeningHistory entry : history) {
                if (entry.episodeId == 6L) {
                    hasEp6 = true;
                    break;
                }
            }
            assertTrue("L'historique doit contenir l'épisode 6", hasEp6);

            // 3. Profil et préférences dans user_profile
            boolean updatedOk = prefsRepo.updateUserName("Nourane TP6");
            assertTrue(updatedOk);
            boolean rejectedInvalid = prefsRepo.updateUserName("123!!");
            assertFalse(rejectedInvalid);

            prefsRepo.toggleTopic("Culture générale");
            UserProfile storedProfile = dao.getUserProfileSync();
            assertNotNull(storedProfile);
            assertEquals("Nourane TP6", storedProfile.displayName);
            assertTrue(storedProfile.preferredTopics.contains("Culture générale"));
            return null;
        });
    }

    @Test
    public void verifyAuthUsernameAndPasswordValidationRules() {
        // Nom d'utilisateur invalide
        assertNotNull(InputValidator.validateUsername(""));
        assertNotNull(InputValidator.validateUsername("  "));
        assertNotNull(InputValidator.validateUsername("ab"));
        assertNotNull(InputValidator.validateUsername("a".repeat(31)));
        assertNotNull(InputValidator.validateUsername("user@bad!"));
        assertNull(InputValidator.validateUsername("nourane_tp6"));
        assertNull(InputValidator.validateUsername("Nourane B"));

        // Mot de passe invalide
        assertNotNull(InputValidator.validatePassword(""));
        assertNotNull(InputValidator.validatePassword("     "));
        assertNotNull(InputValidator.validatePassword("12345"));
        assertNotNull(InputValidator.validatePassword("a".repeat(65)));
        assertNull(InputValidator.validatePassword("discover2026"));
    }

    @Test
    public void verifyPasswordHasherGeneratesUniqueSaltsAndVerifiesPbkdf2Hashes() {
        PasswordHasher.HashedPassword hash1 = PasswordHasher.hashPassword("MonMotDePasse123");
        PasswordHasher.HashedPassword hash2 = PasswordHasher.hashPassword("MonMotDePasse123");

        assertNotEquals("Le sel doit être aléatoire et distinct", hash1.salt, hash2.salt);
        assertFalse(
                "Le hachage ne doit jamais contenir le mot de passe en clair",
                hash1.hash.contains("MonMotDePasse123")
        );
        assertTrue(PasswordHasher.verifyPassword("MonMotDePasse123", hash1.hash, hash1.salt));
        assertFalse(PasswordHasher.verifyPassword("MauvaisMotDePasse", hash1.hash, hash1.salt));
        assertFalse(PasswordHasher.verifyPassword("MonMotDePasse123", "corrupted", "corrupted"));
    }

    @Test
    public void verifyAuthRepositoryRegistersLogsInPersistsSessionAndLogsOut()
            throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        AuthRepository authRepo = new AuthRepository(context);

        // Attendre la fin de l'initialisation asynchrone de la session
        waitForLiveDataMatch(
                authRepo.getSessionState(),
                state -> !(state instanceof AuthSessionState.Loading)
        );

        // 1. Inscription valide
        AuthResult registerResult = runOnWorker(() -> authRepo.register("nourane_test", "secret2026"));
        assertTrue(registerResult instanceof AuthResult.Success);
        AuthResult.Success successRegister = (AuthResult.Success) registerResult;
        assertEquals("nourane_test", successRegister.user.username);
        assertNotEquals("secret2026", successRegister.user.passwordHash);

        // Vérifier la session persistée après inscription
        AuthSessionState sessionAfterRegister = waitForLiveDataMatch(
                authRepo.getSessionState(),
                state -> state instanceof AuthSessionState.Authenticated
        );
        assertTrue(sessionAfterRegister instanceof AuthSessionState.Authenticated);
        assertEquals(
                "nourane_test",
                ((AuthSessionState.Authenticated) sessionAfterRegister).user.username
        );

        // 2. Doublon de nom d'utilisateur refusé (insensible à la casse)
        AuthResult duplicateResult = runOnWorker(() -> authRepo.register("Nourane_Test", "autreSecret99"));
        assertTrue(duplicateResult instanceof AuthResult.Error);
        assertEquals(
                "Ce nom d'utilisateur est déjà utilisé.",
                ((AuthResult.Error) duplicateResult).message
        );

        // 3. Déconnexion supprime la session
        runOnWorker(() -> {
            authRepo.logout();
            return null;
        });
        AuthSessionState sessionAfterLogout = waitForLiveDataMatch(
                authRepo.getSessionState(),
                state -> state instanceof AuthSessionState.Unauthenticated
        );
        assertTrue(sessionAfterLogout instanceof AuthSessionState.Unauthenticated);

        // 4. Connexion avec utilisateur inexistant / mauvais mot de passe
        AuthResult unknownResult = runOnWorker(() -> authRepo.login("inconnu_xyz", "secret2026"));
        assertTrue(unknownResult instanceof AuthResult.Error);
        assertEquals("Utilisateur introuvable.", ((AuthResult.Error) unknownResult).message);

        AuthResult wrongPwdResult = runOnWorker(() -> authRepo.login("nourane_test", "mauvais123"));
        assertTrue(wrongPwdResult instanceof AuthResult.Error);
        assertEquals("Mot de passe incorrect.", ((AuthResult.Error) wrongPwdResult).message);

        // 5. Reconnexion valide restaure la session
        AuthResult loginOk = runOnWorker(() -> authRepo.login("nourane_test", "secret2026"));
        assertTrue(loginOk instanceof AuthResult.Success);
        AuthSessionState sessionAfterLogin = waitForLiveDataMatch(
                authRepo.getSessionState(),
                state -> state instanceof AuthSessionState.Authenticated
        );
        assertTrue(sessionAfterLogin instanceof AuthSessionState.Authenticated);
    }

    private <T> T runOnWorker(@NonNull Callable<T> task) throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            return executor.submit(task).get(5L, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
    }

    private VisualResource findActiveVisualAt(@NonNull List<VisualResource> visuals, int seconds) {
        VisualResource active = null;
        for (VisualResource v : visuals) {
            if (v.timestamp <= seconds && (active == null || v.timestamp > active.timestamp)) {
                active = v;
            }
        }
        return active;
    }

    private String findVisualPathAt(@NonNull List<VisualResource> visuals, int seconds) {
        VisualResource active = findActiveVisualAt(visuals, seconds);
        return active != null ? active.file_path : null;
    }

    /**
     * Observe un LiveData dans Robolectric en drainant le Looper principal jusqu'à
     * obtenir une valeur satisfaisant le prédicat donné (délai maximal 3 secondes).
     */
    private <T> T waitForLiveDataMatch(
            @NonNull LiveData<T> liveData,
            @NonNull Predicate<T> predicate
    ) throws InterruptedException {
        final Object[] result = new Object[1];
        CountDownLatch latch = new CountDownLatch(1);
        Observer<T> observer = value -> {
            if (value != null && predicate.test(value)) {
                result[0] = value;
                latch.countDown();
            }
        };
        liveData.observeForever(observer);
        try {
            long deadline = System.currentTimeMillis() + 3000L;
            while (latch.getCount() > 0 && System.currentTimeMillis() < deadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle();
                if (latch.await(20L, TimeUnit.MILLISECONDS)) {
                    break;
                }
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            @SuppressWarnings("unchecked")
            T typed = (T) result[0];
            return typed;
        } finally {
            liveData.removeObserver(observer);
        }
    }
}
