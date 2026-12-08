package com.example.ui.player;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.data.local.EpisodeTranscriptSeed;
import com.example.data.model.Episode;
import com.example.data.model.TranscriptSegment;
import com.example.data.model.VisualResource;
import com.example.utils.InputValidator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Gère la lecture audio ({@link MediaPlayer}), la narration vocale synchronisée
 * ({@link TextToSpeech}) et la boucle temps réel à 85 ms calculant le visuel actif,
 * le segment karaoké et le spectre vocal.
 *
 * <p>Stratégie audio :
 * <ul>
 *     <li>Si un vrai enregistrement vocal local (ex. {@code audio_voyager} ou {@code audio_dark_side}
 *     dans {@code res/raw/}) est disponible, il est lu directement.</li>
 *     <li>Sinon, pour les épisodes NASA disposant d'un flux officiel et d'une connexion réseau,
 *     le flux MP3 officiel de <i>NASA's Curious Universe</i> est diffusé en streaming.</li>
 *     <li>Pour les pistes d'ambiance locales (Sciences, Psychologie, Philosophie, Culture générale)
 *     ou en mode hors ligne NASA, {@link TextToSpeech} lit la transcription synchronisée dans la langue
 *     de l'épisode ({@link Locale#FRENCH} ou {@link Locale#US}) avec le fond sonore discret.</li>
 * </ul>
 */
public class AudioPlaybackManager implements TextToSpeech.OnInitListener {

    private static final String TAG = "AudioPlaybackManager";
    public static final int BAND_COUNT = 28;
    private static final long TICK_INTERVAL_MS = 85L;
    private static final float BGM_VOLUME_WITH_VOICE = 0.35f;
    private static final float BGM_VOLUME_MUTED_VOICE = 1.0f;

    /**
     * Pistes locales d'ambiance musicale (sans voix enregistrée) : la narration TTS reste active.
     */
    private static final Set<String> AMBIENT_ONLY_RAW_TRACKS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "audio_psychology",
                    "audio_science",
                    "audio_philosophy",
                    "audio_history"
            ))
    );

    /**
     * Flux audio officiels NASA's Curious Universe utilisés si les fichiers locaux
     * {@code audio_voyager.mp3} / {@code audio_dark_side.mp3} ne sont pas présents dans {@code res/raw/}.
     */
    private static final Map<String, String> REMOTE_PODCAST_URLS = createRemotePodcastUrls();

    private static Map<String, String> createRemotePodcastUrls() {
        Map<String, String> map = new HashMap<>();
        map.put(
                "audio_voyager",
                "https://traffic.megaphone.fm/NATIONALAERONAUTICSANDSPACEADMINISTRATION6710865215.mp3"
        );
        map.put(
                "audio_dark_side",
                "https://traffic.megaphone.fm/NATIONALAERONAUTICSANDSPACEADMINISTRATION8321387416.mp3"
        );
        return Collections.unmodifiableMap(map);
    }

    /**
     * Rappel déclenché lorsqu'une nouvelle position d'écoute doit être persistée.
     */
    public interface OnProgressUpdateListener {
        void onProgressUpdate(long episodeId, int positionSeconds);
    }

    private final Context appContext;
    private final OnProgressUpdateListener progressUpdateListener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Nullable
    private MediaPlayer mediaPlayer;
    @Nullable
    private TextToSpeech textToSpeech;
    private boolean ttsReady = false;
    private Locale currentTtsLocale = Locale.FRENCH;
    private boolean usesVirtualTimeline = false;
    private boolean isTrackingActive = false;
    private boolean isPreparingRemote = false;
    private boolean pendingPlayWhenPrepared = false;
    private int pendingSeekSeconds = 0;
    private int currentLoadToken = 0;
    private long lastTickTimestampMs = 0L;

    private List<TranscriptSegment> transcriptSegments = Collections.emptyList();
    private int lastNarratedSegmentIndex = -1;

    private final MutableLiveData<Episode> currentEpisode = new MutableLiveData<>(null);
    private final MutableLiveData<List<VisualResource>> visuals = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> isPlaying = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> currentPositionSeconds = new MutableLiveData<>(0);
    private final MutableLiveData<Long> currentPositionMs = new MutableLiveData<>(0L);
    private final MutableLiveData<Integer> durationSeconds = new MutableLiveData<>(0);
    private final MutableLiveData<VisualResource> activeVisual = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> isShowingCover = new MutableLiveData<>(true);
    private final MutableLiveData<Float> playbackSpeed = new MutableLiveData<>(1.0f);
    private final MutableLiveData<Boolean> ttsEnabled = new MutableLiveData<>(true);
    private final MutableLiveData<Boolean> isRealAudioTrack = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> activeTranscriptIndex = new MutableLiveData<>(-1);
    private final MutableLiveData<Integer> activeSpokenCharIndex = new MutableLiveData<>(null);
    private final MutableLiveData<List<Float>> audioBands = new MutableLiveData<>(createIdleBands());

    private final Runnable progressTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isTrackingActive || !Boolean.TRUE.equals(isPlaying.getValue())) {
                return;
            }
            long now = System.currentTimeMillis();
            long deltaMs = Math.max(0L, Math.min(500L, now - lastTickTimestampMs));
            lastTickTimestampMs = now;

            int durSec = getIntValue(durationSeconds, 0);
            long maxMs = Math.max(1L, durSec * 1000L);
            long currentMsVal = getLongValue(currentPositionMs, 0L);
            float speed = getFloatValue(playbackSpeed, 1.0f);

            long updatedMs;
            if (usesVirtualTimeline) {
                updatedMs = Math.min(maxMs, currentMsVal + (long) (deltaMs * speed));
            } else if (mediaPlayer != null && !isPreparingRemote) {
                long playerPos = currentMsVal;
                try {
                    if (mediaPlayer.isPlaying()) {
                        playerPos = Math.max(0L, Math.min(maxMs, (long) mediaPlayer.getCurrentPosition()));
                    }
                } catch (Exception ignored) {
                }
                updatedMs = playerPos;
            } else {
                updatedMs = currentMsVal;
            }

            int posSec = (int) Math.min(durSec, updatedMs / 1000L);
            currentPositionMs.setValue(updatedMs);
            currentPositionSeconds.setValue(posSec);
            calculateActiveVisual(posSec);
            syncTranscriptNarration(posSec, false);

            if (usesVirtualTimeline && updatedMs >= maxMs) {
                completeEpisodePlayback();
                return;
            }

            audioBands.setValue(buildCadenceBands(updatedMs));
            mainHandler.postDelayed(this, TICK_INTERVAL_MS);
        }
    };

    public AudioPlaybackManager(
            @NonNull Context context,
            @NonNull OnProgressUpdateListener onProgressUpdate
    ) {
        this.appContext = context.getApplicationContext();
        this.progressUpdateListener = onProgressUpdate;
        try {
            this.textToSpeech = new TextToSpeech(this.appContext, this);
        } catch (Exception e) {
            Log.e(TAG, "Erreur d'initialisation du moteur TextToSpeech", e);
        }
    }

    // --- Getters LiveData observables ---

    @NonNull
    public LiveData<Episode> getCurrentEpisode() {
        return currentEpisode;
    }

    @NonNull
    public LiveData<List<VisualResource>> getVisuals() {
        return visuals;
    }

    @NonNull
    public LiveData<Boolean> getIsPlaying() {
        return isPlaying;
    }

    @NonNull
    public LiveData<Integer> getCurrentPositionSeconds() {
        return currentPositionSeconds;
    }

    @NonNull
    public LiveData<Long> getCurrentPositionMs() {
        return currentPositionMs;
    }

    @NonNull
    public LiveData<Integer> getDurationSeconds() {
        return durationSeconds;
    }

    @NonNull
    public LiveData<VisualResource> getActiveVisual() {
        return activeVisual;
    }

    @NonNull
    public LiveData<Boolean> getIsShowingCover() {
        return isShowingCover;
    }

    @NonNull
    public LiveData<Float> getPlaybackSpeed() {
        return playbackSpeed;
    }

    @NonNull
    public LiveData<Boolean> getTtsEnabled() {
        return ttsEnabled;
    }

    @NonNull
    public LiveData<Boolean> getIsRealAudioTrack() {
        return isRealAudioTrack;
    }

    @NonNull
    public LiveData<Integer> getActiveTranscriptIndex() {
        return activeTranscriptIndex;
    }

    @NonNull
    public LiveData<Integer> getActiveSpokenCharIndex() {
        return activeSpokenCharIndex;
    }

    @NonNull
    public LiveData<List<Float>> getAudioBands() {
        return audioBands;
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && textToSpeech != null) {
            textToSpeech.setAudioAttributes(
                    new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
            );
            applyTtsLanguage(currentTtsLocale);
            textToSpeech.setSpeechRate(getFloatValue(playbackSpeed, 1.0f));
            textToSpeech.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String utteranceId) {
                    Integer segIdx = parseSegmentIndex(utteranceId);
                    if (segIdx != null) {
                        mainHandler.post(() -> {
                            activeTranscriptIndex.setValue(segIdx);
                            activeSpokenCharIndex.setValue(0);
                        });
                    }
                }

                @Override
                public void onRangeStart(String utteranceId, int start, int end, int frame) {
                    Integer segIdx = parseSegmentIndex(utteranceId);
                    if (segIdx != null) {
                        mainHandler.post(() -> {
                            if (segIdx == getIntValue(activeTranscriptIndex, -1)) {
                                activeSpokenCharIndex.setValue(start);
                            }
                        });
                    }
                }

                @Override
                public void onDone(String utteranceId) {
                    Integer segIdx = parseSegmentIndex(utteranceId);
                    if (segIdx != null) {
                        mainHandler.post(() -> {
                            if (segIdx == getIntValue(activeTranscriptIndex, -1)
                                    && segIdx >= 0 && segIdx < transcriptSegments.size()) {
                                activeSpokenCharIndex.setValue(transcriptSegments.get(segIdx).text.length());
                            }
                        });
                    }
                }

                @Override
                public void onError(String utteranceId) {
                    Log.w(TAG, "Erreur TTS sur le segment : " + utteranceId);
                }
            });
            ttsReady = true;

            if (Boolean.TRUE.equals(isPlaying.getValue())
                    && Boolean.TRUE.equals(ttsEnabled.getValue())
                    && !Boolean.TRUE.equals(isRealAudioTrack.getValue())) {
                syncTranscriptNarration(getIntValue(currentPositionSeconds, 0), true);
            }
        } else {
            Log.e(TAG, "Échec d'initialisation TextToSpeech (status=" + status + ")");
        }
    }

    /**
     * Charge un épisode et ses visuels synchronisés puis démarre éventuellement la lecture.
     */
    public void playEpisode(
            @NonNull Episode episode,
            @NonNull List<VisualResource> resourceList,
            int initialPositionSeconds,
            boolean autoPlay
    ) {
        Episode current = currentEpisode.getValue();
        boolean sameEpisode = current != null && current.id == episode.id;
        if (sameEpisode && (mediaPlayer != null || isPreparingRemote)) {
            if (autoPlay && !Boolean.TRUE.equals(isPlaying.getValue())) {
                resume();
            }
            return;
        }

        stop();
        final int loadToken = ++currentLoadToken;

        List<VisualResource> sortedVisuals = new ArrayList<>(resourceList);
        Collections.sort(sortedVisuals, Comparator.comparingInt(v -> v.timestamp));

        currentEpisode.setValue(episode);
        visuals.setValue(Collections.unmodifiableList(sortedVisuals));
        transcriptSegments = EpisodeTranscriptSeed.getForEpisode(episode.id);
        durationSeconds.setValue(episode.duration);

        currentTtsLocale = isEnglishEpisode(episode) ? Locale.US : Locale.FRENCH;
        if (ttsReady) {
            applyTtsLanguage(currentTtsLocale);
        }

        int clampedStart = Math.max(0, Math.min(episode.duration, initialPositionSeconds));
        currentPositionSeconds.setValue(clampedStart);
        currentPositionMs.setValue(clampedStart * 1000L);
        lastNarratedSegmentIndex = -1;
        activeTranscriptIndex.setValue(-1);
        activeSpokenCharIndex.setValue(null);
        calculateActiveVisual(clampedStart);

        int rawResId = appContext.getResources().getIdentifier(
                episode.audio_path, "raw", appContext.getPackageName());

        if (rawResId != 0) {
            // Ressource locale présente dans res/raw/
            startLocalMediaPlayer(episode, rawResId, isSpokenRawTrack(episode, rawResId), clampedStart, autoPlay);
            return;
        }

        // Aucun fichier local pour cet épisode (ex. NASA) : tenter le flux officiel en ligne
        String remoteUrl = REMOTE_PODCAST_URLS.get(episode.audio_path);
        if (remoteUrl != null && InputValidator.isNetworkAvailable(appContext)) {
            startRemoteStreamingPlayer(episode, remoteUrl, clampedStart, autoPlay, loadToken);
        } else {
            // Repli hors ligne : piste d'ambiance locale + narration vocale TTS en langue de l'épisode
            int fallbackId = appContext.getResources().getIdentifier(
                    "audio_psychology", "raw", appContext.getPackageName());
            startLocalMediaPlayer(episode, fallbackId, false, clampedStart, autoPlay);
        }
    }

    private void startRemoteStreamingPlayer(
            @NonNull Episode episode,
            @NonNull String remoteUrl,
            int initialPositionSeconds,
            boolean autoPlay,
            int loadToken
    ) {
        MediaPlayer remotePlayer = new MediaPlayer();
        try {
            remotePlayer.setAudioAttributes(
                    new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
            );
            remotePlayer.setDataSource(remoteUrl);
            mediaPlayer = remotePlayer;
            isPreparingRemote = true;
            pendingPlayWhenPrepared = autoPlay;
            pendingSeekSeconds = initialPositionSeconds;
            usesVirtualTimeline = false;
            isRealAudioTrack.setValue(true);
            isPlaying.setValue(autoPlay);

            remotePlayer.setOnPreparedListener(mp -> {
                if (loadToken != currentLoadToken || mediaPlayer != mp) {
                    try {
                        mp.release();
                    } catch (Exception ignored) {
                    }
                    return;
                }
                isPreparingRemote = false;
                usesVirtualTimeline = false;
                isRealAudioTrack.setValue(true);

                int preparedDurMs = Math.max(0, mp.getDuration());
                long episodeDurationMs = episode.duration * 1000L;
                if (preparedDurMs > episodeDurationMs) {
                    durationSeconds.setValue(Math.max(episode.duration, preparedDurMs / 1000));
                }

                mp.setVolume(1.0f, 1.0f);
                applySpeed(getFloatValue(playbackSpeed, 1.0f));

                if (pendingSeekSeconds > 0 && preparedDurMs > 0) {
                    mp.seekTo(Math.min(pendingSeekSeconds * 1000, preparedDurMs));
                }
                calculateActiveVisual(pendingSeekSeconds);

                mp.setOnCompletionListener(finished -> completeEpisodePlayback());

                if (pendingPlayWhenPrepared) {
                    mp.start();
                    isPlaying.setValue(true);
                    lastTickTimestampMs = System.currentTimeMillis();
                    syncTranscriptNarration(pendingSeekSeconds, true);
                    startProgressTracking();
                } else {
                    isPlaying.setValue(false);
                }
            });

            remotePlayer.setOnErrorListener((mp, what, extra) -> {
                if (loadToken != currentLoadToken) {
                    return true;
                }
                Log.w(TAG, "Échec du streaming NASA (what=" + what + ", extra=" + extra + "), bascule vers TTS.");
                isPreparingRemote = false;
                try {
                    mp.release();
                } catch (Exception ignored) {
                }
                if (mediaPlayer == mp) {
                    mediaPlayer = null;
                }
                int fallbackId = appContext.getResources().getIdentifier(
                        "audio_psychology", "raw", appContext.getPackageName());
                startLocalMediaPlayer(
                        episode,
                        fallbackId,
                        false,
                        getIntValue(currentPositionSeconds, pendingSeekSeconds),
                        pendingPlayWhenPrepared
                );
                return true;
            });

            remotePlayer.prepareAsync();
        } catch (Exception e) {
            Log.w(TAG, "Impossible de préparer le flux NASA, bascule vers TTS.", e);
            isPreparingRemote = false;
            try {
                remotePlayer.release();
            } catch (Exception ignored) {
            }
            mediaPlayer = null;
            int fallbackId = appContext.getResources().getIdentifier(
                    "audio_psychology", "raw", appContext.getPackageName());
            startLocalMediaPlayer(episode, fallbackId, false, initialPositionSeconds, autoPlay);
        }
    }

    private void startLocalMediaPlayer(
            @NonNull Episode episode,
            int rawResId,
            boolean realSpokenTrack,
            int clampedStart,
            boolean autoPlay
    ) {
        MediaPlayer player = rawResId != 0 ? MediaPlayer.create(appContext, rawResId) : null;
        isPreparingRemote = false;

        if (player == null) {
            // Mode purement TTS / chronologie virtuelle si aucune ressource audio n'est disponible
            Log.w(TAG, "MediaPlayer indisponible pour " + episode.audio_path + ", mode TTS pur activé.");
            mediaPlayer = null;
            usesVirtualTimeline = true;
            isRealAudioTrack.setValue(false);
            if (autoPlay) {
                isPlaying.setValue(true);
                lastTickTimestampMs = System.currentTimeMillis();
                syncTranscriptNarration(clampedStart, true);
                startProgressTracking();
            } else {
                isPlaying.setValue(false);
            }
            return;
        }

        mediaPlayer = player;
        int rawPlayerDurationMs = Math.max(0, player.getDuration());
        long episodeDurationMs = episode.duration * 1000L;
        usesVirtualTimeline = rawPlayerDurationMs >= 1 && rawPlayerDurationMs < (episodeDurationMs - 2000L);
        boolean effectiveRealTrack = realSpokenTrack && !usesVirtualTimeline && rawPlayerDurationMs > 0;
        isRealAudioTrack.setValue(effectiveRealTrack);

        updateBackgroundVolume();
        if (usesVirtualTimeline) {
            player.setLooping(true);
        } else if (rawPlayerDurationMs > episodeDurationMs) {
            durationSeconds.setValue(Math.max(episode.duration, rawPlayerDurationMs / 1000));
        }

        applySpeed(getFloatValue(playbackSpeed, 1.0f));

        if (clampedStart > 0 && rawPlayerDurationMs > 0) {
            int seekMs = usesVirtualTimeline
                    ? (clampedStart * 1000) % rawPlayerDurationMs
                    : Math.min(clampedStart * 1000, rawPlayerDurationMs);
            player.seekTo(seekMs);
        }

        calculateActiveVisual(clampedStart);

        player.setOnCompletionListener(mp -> {
            if (!usesVirtualTimeline) {
                completeEpisodePlayback();
            }
        });

        if (autoPlay) {
            player.start();
            isPlaying.setValue(true);
            lastTickTimestampMs = System.currentTimeMillis();
            syncTranscriptNarration(clampedStart, true);
            startProgressTracking();
        } else {
            isPlaying.setValue(false);
        }
    }

    private static boolean isSpokenRawTrack(@NonNull Episode episode, int rawResId) {
        if (rawResId == 0) {
            return false;
        }
        // Les 4 pistes locales intégrées (Psychologie, Sciences, Philosophie, Culture générale)
        // sont des ambiances sonores de fond : on conserve la narration vocale TTS en français.
        return !AMBIENT_ONLY_RAW_TRACKS.contains(episode.audio_path);
    }

    private static boolean isEnglishEpisode(@NonNull Episode episode) {
        return "NASA".equalsIgnoreCase(episode.category)
                || episode.id == 5L
                || episode.id == 6L;
    }

    private void applyTtsLanguage(@NonNull Locale targetLocale) {
        if (textToSpeech == null) {
            return;
        }
        int result = textToSpeech.setLanguage(targetLocale);
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (Locale.US.equals(targetLocale)) {
                int enFallback = textToSpeech.setLanguage(Locale.ENGLISH);
                if (enFallback == TextToSpeech.LANG_MISSING_DATA
                        || enFallback == TextToSpeech.LANG_NOT_SUPPORTED) {
                    textToSpeech.setLanguage(Locale.getDefault());
                }
            } else {
                textToSpeech.setLanguage(Locale.getDefault());
            }
        }
    }

    private void updateBackgroundVolume() {
        float vol;
        if (Boolean.TRUE.equals(isRealAudioTrack.getValue())) {
            vol = 1.0f;
        } else if (Boolean.TRUE.equals(ttsEnabled.getValue())) {
            vol = BGM_VOLUME_WITH_VOICE;
        } else {
            vol = BGM_VOLUME_MUTED_VOICE;
        }
        if (mediaPlayer != null && !isPreparingRemote) {
            try {
                mediaPlayer.setVolume(vol, vol);
            } catch (Exception ignored) {
            }
        }
    }

    private void completeEpisodePlayback() {
        isPlaying.setValue(false);
        int dur = getIntValue(durationSeconds, 0);
        currentPositionSeconds.setValue(dur);
        currentPositionMs.setValue(dur * 1000L);
        audioBands.setValue(createIdleBands());
        activeSpokenCharIndex.setValue(null);
        stopProgressTracking();
        if (textToSpeech != null) {
            textToSpeech.stop();
        }
        if (mediaPlayer != null && !isPreparingRemote) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.pause();
                }
            } catch (Exception ignored) {
            }
        }
        Episode ep = currentEpisode.getValue();
        if (ep != null) {
            progressUpdateListener.onProgressUpdate(ep.id, 0);
        }
    }

    /**
     * Met la lecture en pause et sauvegarde immédiatement la progression en base locale.
     */
    public void pause() {
        pendingPlayWhenPrepared = false;
        if (mediaPlayer != null && !isPreparingRemote) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.pause();
                }
            } catch (Exception ignored) {
            }
        }
        isPlaying.setValue(false);
        audioBands.setValue(createIdleBands());
        stopProgressTracking();
        if (textToSpeech != null) {
            textToSpeech.stop();
        }
        lastNarratedSegmentIndex = -1;
        saveCurrentProgress();
    }

    /**
     * Reprend la lecture de l'épisode courant à la position enregistrée.
     */
    public void resume() {
        if (isPreparingRemote) {
            pendingPlayWhenPrepared = true;
            isPlaying.setValue(true);
            return;
        }
        if (mediaPlayer != null) {
            int pos = getIntValue(currentPositionSeconds, 0);
            int dur = getIntValue(durationSeconds, 0);
            if (dur > 0 && pos >= dur) {
                currentPositionSeconds.setValue(0);
                currentPositionMs.setValue(0L);
                mediaPlayer.seekTo(0);
                calculateActiveVisual(0);
            }
            updateBackgroundVolume();
            applySpeed(getFloatValue(playbackSpeed, 1.0f));
            mediaPlayer.start();
            isPlaying.setValue(true);
            lastTickTimestampMs = System.currentTimeMillis();
            syncTranscriptNarration(getIntValue(currentPositionSeconds, 0), true);
            startProgressTracking();
        } else if (usesVirtualTimeline && currentEpisode.getValue() != null) {
            int pos = getIntValue(currentPositionSeconds, 0);
            int dur = getIntValue(durationSeconds, 0);
            if (dur > 0 && pos >= dur) {
                currentPositionSeconds.setValue(0);
                currentPositionMs.setValue(0L);
                calculateActiveVisual(0);
            }
            isPlaying.setValue(true);
            lastTickTimestampMs = System.currentTimeMillis();
            syncTranscriptNarration(getIntValue(currentPositionSeconds, 0), true);
            startProgressTracking();
        } else {
            Episode ep = currentEpisode.getValue();
            List<VisualResource> visList = visuals.getValue();
            if (ep != null) {
                playEpisode(
                        ep,
                        visList != null ? visList : Collections.emptyList(),
                        getIntValue(currentPositionSeconds, 0),
                        true
                );
            }
        }
    }

    /**
     * Alterne entre lecture et pause.
     */
    public void togglePlayPause() {
        if (Boolean.TRUE.equals(isPlaying.getValue())) {
            pause();
        } else {
            resume();
        }
    }

    /**
     * Déplace la tête de lecture vers un horodatage précis en secondes et met à jour le visuel actif.
     */
    public void seekToSeconds(int seconds) {
        int dur = getIntValue(durationSeconds, 0);
        int clampedSec = Math.max(0, Math.min(dur, seconds));
        currentPositionSeconds.setValue(clampedSec);
        currentPositionMs.setValue(clampedSec * 1000L);
        lastTickTimestampMs = System.currentTimeMillis();

        if (isPreparingRemote) {
            pendingSeekSeconds = clampedSec;
        } else if (mediaPlayer != null) {
            try {
                int rawDur = Math.max(1, mediaPlayer.getDuration());
                int targetMs = usesVirtualTimeline
                        ? (clampedSec * 1000) % rawDur
                        : Math.max(0, Math.min(rawDur, clampedSec * 1000));
                mediaPlayer.seekTo(targetMs);
            } catch (Exception ignored) {
            }
        }

        calculateActiveVisual(clampedSec);
        if (Boolean.TRUE.equals(isPlaying.getValue())) {
            syncTranscriptNarration(clampedSec, true);
        } else {
            lastNarratedSegmentIndex = -1;
            activeSpokenCharIndex.setValue(null);
        }
        saveCurrentProgress();
    }

    /**
     * Déplace la lecture relativement de {@code deltaSeconds} secondes.
     */
    public void seekRelative(int deltaSeconds) {
        int pos = getIntValue(currentPositionSeconds, 0);
        int dur = getIntValue(durationSeconds, 0);
        int newPos = Math.max(0, Math.min(dur, pos + deltaSeconds));
        seekToSeconds(newPos);
    }

    /**
     * Modifie la vitesse de lecture (ex. 1.0x, 1.25x, 1.5x).
     */
    public void setSpeed(float speed) {
        playbackSpeed.setValue(speed);
        applySpeed(speed);
        if (Boolean.TRUE.equals(isPlaying.getValue())
                && Boolean.TRUE.equals(ttsEnabled.getValue())
                && !Boolean.TRUE.equals(isRealAudioTrack.getValue())) {
            syncTranscriptNarration(getIntValue(currentPositionSeconds, 0), true);
        }
    }

    private void applySpeed(float speed) {
        if (textToSpeech != null) {
            textToSpeech.setSpeechRate(speed);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && mediaPlayer != null && !isPreparingRemote) {
            try {
                PlaybackParams params = mediaPlayer.getPlaybackParams();
                if (params == null) {
                    params = new PlaybackParams();
                }
                params.setSpeed(speed);
                mediaPlayer.setPlaybackParams(params);
            } catch (Exception e) {
                Log.w(TAG, "Erreur d'ajustement PlaybackParams", e);
            }
        }
    }

    /**
     * Active ou coupe la voix de narration TTS.
     */
    public void toggleTts() {
        boolean newState = !Boolean.TRUE.equals(ttsEnabled.getValue());
        ttsEnabled.setValue(newState);
        updateBackgroundVolume();
        if (!newState) {
            if (textToSpeech != null) {
                textToSpeech.stop();
            }
            lastNarratedSegmentIndex = -1;
            activeSpokenCharIndex.setValue(null);
        } else if (Boolean.TRUE.equals(isPlaying.getValue())) {
            syncTranscriptNarration(getIntValue(currentPositionSeconds, 0), true);
        }
    }

    /**
     * Calcule le dernier visuel dont l'horodatage est inférieur ou égal à {@code positionSeconds}.
     */
    private void calculateActiveVisual(int positionSeconds) {
        List<VisualResource> allVisuals = visuals.getValue();
        if (allVisuals == null || allVisuals.isEmpty()) {
            isShowingCover.setValue(true);
            activeVisual.setValue(null);
            return;
        }

        int firstTimestamp = allVisuals.get(0).timestamp;
        if (positionSeconds < firstTimestamp) {
            isShowingCover.setValue(true);
            activeVisual.setValue(null);
        } else {
            VisualResource active = null;
            for (VisualResource v : allVisuals) {
                if (v.timestamp <= positionSeconds) {
                    if (active == null || v.timestamp >= active.timestamp) {
                        active = v;
                    }
                }
            }
            if (active != null) {
                isShowingCover.setValue(false);
                activeVisual.setValue(active);
            }
        }
    }

    private void syncTranscriptNarration(int positionSeconds, boolean forceSpeak) {
        if (transcriptSegments.isEmpty()) {
            return;
        }

        int segIdx = DynamicPaletteHelper.findActiveSegmentIndex(transcriptSegments, positionSeconds);

        if (Boolean.TRUE.equals(isRealAudioTrack.getValue())) {
            activeTranscriptIndex.setValue(segIdx);
            activeSpokenCharIndex.setValue(null);
            return;
        }

        if (!Boolean.TRUE.equals(ttsEnabled.getValue())
                || !ttsReady
                || !Boolean.TRUE.equals(isPlaying.getValue())) {
            return;
        }

        if (forceSpeak || segIdx != lastNarratedSegmentIndex) {
            lastNarratedSegmentIndex = segIdx;
            activeTranscriptIndex.setValue(segIdx);
            activeSpokenCharIndex.setValue(0);
            TranscriptSegment segment = transcriptSegments.get(segIdx);
            if (textToSpeech != null) {
                Bundle params = new Bundle();
                applyTtsLanguage(currentTtsLocale);
                textToSpeech.setSpeechRate(getFloatValue(playbackSpeed, 1.0f));
                textToSpeech.speak(segment.text, TextToSpeech.QUEUE_FLUSH, params, "seg_" + segIdx);
            }
        }
    }

    private void startProgressTracking() {
        stopProgressTracking();
        isTrackingActive = true;
        lastTickTimestampMs = System.currentTimeMillis();
        mainHandler.postDelayed(progressTickRunnable, TICK_INTERVAL_MS);
    }

    private void stopProgressTracking() {
        isTrackingActive = false;
        mainHandler.removeCallbacks(progressTickRunnable);
    }

    @NonNull
    private static List<Float> buildCadenceBands(long posMs) {
        double t = posMs / 1000.0;
        float speechEnvelope = (float) Math.max(0.2, Math.min(1.0,
                0.55 + 0.45 * Math.sin(t * 3.8) * Math.sin(t * 1.4)));
        List<Float> result = new ArrayList<>(BAND_COUNT);
        float half = BAND_COUNT / 2.0f;
        for (int idx = 0; idx < BAND_COUNT; idx++) {
            float centerFactor = 1.0f - (Math.abs(idx - half) / half) * 0.45f;
            float wave = (float) (0.5 + 0.5 * Math.sin(t * 7.5 + idx * 0.65));
            float harmonic = (float) (0.5 + 0.5 * Math.sin(t * 12.0 - idx * 0.4));
            float raw = 0.14f + speechEnvelope * centerFactor * (0.45f * wave + 0.35f * harmonic);
            result.add(Math.max(0.10f, Math.min(0.98f, raw)));
        }
        return result;
    }

    @NonNull
    private static List<Float> createIdleBands() {
        List<Float> bands = new ArrayList<>(BAND_COUNT);
        for (int i = 0; i < BAND_COUNT; i++) {
            bands.add(0.08f);
        }
        return bands;
    }

    /**
     * Persiste la position de lecture actuelle de l'épisode en cours vers la base Room.
     */
    public void saveCurrentProgress() {
        Episode ep = currentEpisode.getValue();
        if (ep != null) {
            progressUpdateListener.onProgressUpdate(ep.id, getIntValue(currentPositionSeconds, 0));
        }
    }

    /**
     * Arrête la lecture en cours et libère le {@link MediaPlayer}.
     */
    public void stop() {
        currentLoadToken++;
        isPreparingRemote = false;
        pendingPlayWhenPrepared = false;
        pendingSeekSeconds = 0;
        stopProgressTracking();
        if (textToSpeech != null) {
            try {
                textToSpeech.stop();
            } catch (Exception ignored) {
            }
        }
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
            } catch (Exception ignored) {
            }
            try {
                mediaPlayer.release();
            } catch (Exception e) {
                Log.w(TAG, "Erreur lors de l'arrêt du lecteur MediaPlayer", e);
            }
            mediaPlayer = null;
        }
        usesVirtualTimeline = false;
        isRealAudioTrack.setValue(false);
        lastNarratedSegmentIndex = -1;
        activeTranscriptIndex.setValue(-1);
        activeSpokenCharIndex.setValue(null);
        isPlaying.setValue(false);
        audioBands.setValue(createIdleBands());
    }

    /**
     * Libère définitivement les ressources audio et TTS (appelé lors de {@code onCleared}).
     */
    public void release() {
        stop();
        if (textToSpeech != null) {
            try {
                textToSpeech.shutdown();
            } catch (Exception e) {
                Log.w(TAG, "Erreur lors de l'arrêt de TextToSpeech", e);
            }
            textToSpeech = null;
        }
    }

    @Nullable
    private static Integer parseSegmentIndex(@Nullable String utteranceId) {
        if (utteranceId == null || !utteranceId.startsWith("seg_")) {
            return null;
        }
        try {
            return Integer.parseInt(utteranceId.substring(4));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static int getIntValue(@NonNull LiveData<Integer> liveData, int fallback) {
        Integer value = liveData.getValue();
        return value != null ? value : fallback;
    }

    private static long getLongValue(@NonNull LiveData<Long> liveData, long fallback) {
        Long value = liveData.getValue();
        return value != null ? value : fallback;
    }

    private static float getFloatValue(@NonNull LiveData<Float> liveData, float fallback) {
        Float value = liveData.getValue();
        return value != null ? value : fallback;
    }
}
