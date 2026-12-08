package com.example.ui.player;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.LruCache;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.palette.graphics.Palette;
import com.bumptech.glide.Glide;
import com.example.R;
import com.example.data.model.TranscriptSegment;
import com.example.utils.FormatUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Regroupe les utilitaires visuels du lecteur audio-visuel :
 * <ul>
 *     <li>Extraction asynchrone de palette dynamique ({@link Palette}) avec cache LRU ;</li>
 *     <li>Contrôleur d'animation Ken Burns ({@link ObjectAnimator}) et fondu 850 ms ;</li>
 *     <li>Mise en forme karaoké des sous-titres synchronisés via {@link SpannableStringBuilder}.</li>
 * </ul>
 */
public final class DynamicPaletteHelper {

    /**
     * Couleurs extraites pour habiller le lecteur normal et le mode immersion.
     */
    public static final class PaletteColors {
        @ColorInt
        public final int accentColor;
        @ColorInt
        public final int darkBackgroundColor;
        @ColorInt
        public final int surfaceTintColor;

        public PaletteColors(
                @ColorInt int accentColor,
                @ColorInt int darkBackgroundColor,
                @ColorInt int surfaceTintColor
        ) {
            this.accentColor = accentColor;
            this.darkBackgroundColor = darkBackgroundColor;
            this.surfaceTintColor = surfaceTintColor;
        }
    }

    /**
     * Rappel retournant les couleurs extraites sur le thread principal.
     */
    public interface PaletteCallback {
        void onPaletteReady(@NonNull String resName, @NonNull PaletteColors palette);
    }

    private static final LruCache<String, PaletteColors> PALETTE_CACHE = new LruCache<>(32);
    private static final ExecutorService PALETTE_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private DynamicPaletteHelper() {
        // Classe utilitaire non instanciable
    }

    /**
     * Retourne la palette par défaut DISCOVER (lavande + fond bleu nuit).
     */
    @NonNull
    public static PaletteColors defaultPalette(@NonNull Context context) {
        return new PaletteColors(
                ContextCompat.getColor(context, R.color.discover_lavender),
                ContextCompat.getColor(context, R.color.discover_background),
                ContextCompat.getColor(context, R.color.discover_surface)
        );
    }

    /**
     * Extrait en arrière-plan la palette dominante du visuel {@code resName} (avec cache LRU).
     */
    public static void extractPaletteAsync(
            @NonNull Context context,
            @NonNull String resName,
            @NonNull PaletteCallback callback
    ) {
        final Context appContext = context.getApplicationContext();
        final String cacheKey = appContext.getPackageName() + ":" + resName;
        PaletteColors cached = PALETTE_CACHE.get(cacheKey);
        if (cached != null) {
            callback.onPaletteReady(resName, cached);
            return;
        }

        final int defaultLavender = ContextCompat.getColor(appContext, R.color.discover_lavender);
        final int defaultLavenderLight = ContextCompat.getColor(appContext, R.color.discover_lavender_light);
        final int defaultBg = ContextCompat.getColor(appContext, R.color.discover_background);
        final int defaultSurface = ContextCompat.getColor(appContext, R.color.discover_surface);

        PALETTE_EXECUTOR.execute(() -> {
            PaletteColors extracted = null;
            try {
                int resId = FormatUtils.resolveDrawableId(appContext, resName);
                if (resId != 0) {
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 4;
                    Bitmap bitmap = BitmapFactory.decodeResource(appContext.getResources(), resId, opts);
                    if (bitmap != null) {
                        Palette palette = Palette.from(bitmap).maximumColorCount(16).generate();
                        bitmap.recycle();

                        int rawVibrant = palette.getLightVibrantColor(palette.getVibrantColor(0));
                        int accent;
                        if (rawVibrant != 0) {
                            accent = ColorUtils.calculateLuminance(rawVibrant) < 0.28
                                    ? ColorUtils.blendARGB(rawVibrant, defaultLavenderLight, 0.55f)
                                    : rawVibrant;
                        } else {
                            accent = defaultLavender;
                        }

                        int rawDark = palette.getDarkVibrantColor(palette.getDarkMutedColor(0));
                        int darkBg = rawDark != 0
                                ? ColorUtils.blendARGB(rawDark, defaultBg, 0.62f)
                                : defaultBg;

                        int rawSurface = palette.getMutedColor(palette.getDarkMutedColor(0));
                        int surfaceTint = rawSurface != 0
                                ? ColorUtils.blendARGB(rawSurface, defaultSurface, 0.72f)
                                : defaultSurface;

                        extracted = new PaletteColors(accent, darkBg, surfaceTint);
                    }
                }
            } catch (Exception ignored) {
                extracted = null;
            }

            final PaletteColors result = extracted != null
                    ? extracted
                    : new PaletteColors(defaultLavender, defaultBg, defaultSurface);
            if (extracted != null) {
                PALETTE_CACHE.put(cacheKey, extracted);
            }
            MAIN_HANDLER.post(() -> callback.onPaletteReady(resName, result));
        });
    }

    /**
     * Recherche l'index du segment de transcription actif à {@code positionSeconds}.
     */
    public static int findActiveSegmentIndex(
            @NonNull List<TranscriptSegment> segments,
            int positionSeconds
    ) {
        if (segments.isEmpty()) {
            return 0;
        }
        for (int i = 0; i < segments.size(); i++) {
            TranscriptSegment seg = segments.get(i);
            if (positionSeconds >= seg.startSeconds && positionSeconds < seg.endSeconds) {
                return i;
            }
        }
        int lastMatching = 0;
        for (int i = 0; i < segments.size(); i++) {
            if (positionSeconds >= segments.get(i).startSeconds) {
                lastMatching = i;
            }
        }
        return lastMatching;
    }

    /**
     * Construit le texte stylisé karaoké en mettant en évidence les mots déjà lus,
     * le mot actif et les mots à venir.
     */
    @NonNull
    public static SpannableStringBuilder buildKaraokeText(
            @NonNull Context context,
            @NonNull TranscriptSegment activeSegment,
            int activeIndex,
            long currentPositionMs,
            int activeTranscriptIndex,
            @Nullable Integer activeSpokenCharIndex,
            @ColorInt int accentColor
    ) {
        String[] rawTokens = activeSegment.text.split(" ");
        List<String> words = new ArrayList<>();
        for (String token : rawTokens) {
            if (!token.trim().isEmpty()) {
                words.add(token);
            }
        }

        int activeWordIndex;
        if (words.isEmpty()) {
            activeWordIndex = 0;
        } else if (activeTranscriptIndex == activeIndex && activeSpokenCharIndex != null) {
            if (activeSpokenCharIndex >= activeSegment.text.length()) {
                activeWordIndex = words.size();
            } else {
                int cursor = 0;
                int matched = 0;
                for (int i = 0; i < words.size(); i++) {
                    String word = words.get(i);
                    int idxFound = activeSegment.text.indexOf(word, cursor);
                    int wordStart = Math.max(cursor, idxFound);
                    int wordEnd = wordStart + word.length();
                    matched = i;
                    if (activeSpokenCharIndex <= wordEnd) {
                        break;
                    }
                    cursor = wordEnd;
                }
                activeWordIndex = matched;
            }
        } else {
            long startMs = activeSegment.startSeconds * 1000L;
            long endMs = Math.max(startMs + 1000L, activeSegment.endSeconds * 1000L);
            float fraction = (float) (currentPositionMs - startMs) / (float) (endMs - startMs);
            fraction = Math.max(0f, Math.min(1f, fraction));
            activeWordIndex = Math.max(0, Math.min(words.size() - 1, (int) (fraction * words.size())));
        }

        int primaryColor = ContextCompat.getColor(context, R.color.discover_text_primary);
        int upcomingColor = ColorUtils.setAlphaComponent(
                ContextCompat.getColor(context, R.color.discover_text_secondary),
                Math.round(255 * 0.55f)
        );
        int activeBgColor = ColorUtils.setAlphaComponent(accentColor, Math.round(255 * 0.16f));

        SpannableStringBuilder ssb = new SpannableStringBuilder();
        for (int i = 0; i < words.size(); i++) {
            String word = words.get(i);
            int start = ssb.length();
            ssb.append(word);
            int end = ssb.length();

            if (i < activeWordIndex) {
                ssb.setSpan(new ForegroundColorSpan(primaryColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (i == activeWordIndex) {
                ssb.setSpan(new ForegroundColorSpan(accentColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new BackgroundColorSpan(activeBgColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                ssb.setSpan(new ForegroundColorSpan(upcomingColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }

            if (i < words.size() - 1) {
                ssb.append(" ");
            }
        }
        return ssb;
    }

    /**
     * Contrôleur d'animation Ken Burns (zoom + panoramique continu via {@link ObjectAnimator})
     * et transition fondue de 850 ms lors d'un changement de visuel.
     */
    public static final class KenBurnsController {
        private final ImageView imageView;
        @Nullable
        private AnimatorSet animatorSet;
        @Nullable
        private String currentResName;
        private boolean isAnimating = false;

        public KenBurnsController(@NonNull ImageView imageView) {
            this.imageView = imageView;
        }

        /**
         * Charge le visuel demandé (avec fondu de 850 ms en cas de changement) et met à jour l'état animé.
         */
        public void bind(@NonNull String resName, boolean isPlaying) {
            if (!resName.equals(currentResName)) {
                currentResName = resName;
                int resId = FormatUtils.resolveDrawableId(imageView.getContext(), resName);
                if (resId != 0) {
                    imageView.animate().cancel();
                    imageView.setAlpha(0.15f);
                    Glide.with(imageView).load(resId).centerCrop().into(imageView);
                    imageView.animate().alpha(1.0f).setDuration(850L).start();
                }
            }
            setPlaying(isPlaying);
        }

        private void setPlaying(boolean isPlaying) {
            if (isPlaying == isAnimating && animatorSet != null) {
                return;
            }
            isAnimating = isPlaying;
            if (isPlaying) {
                if (animatorSet == null) {
                    buildAnimators();
                }
                if (animatorSet != null) {
                    if (animatorSet.isPaused()) {
                        animatorSet.resume();
                    } else if (!animatorSet.isStarted()) {
                        animatorSet.start();
                    }
                }
            } else if (animatorSet != null && animatorSet.isRunning()) {
                animatorSet.pause();
            }
        }

        private void buildAnimators() {
            LinearInterpolator linear = new LinearInterpolator();

            ObjectAnimator scaleX = ObjectAnimator.ofFloat(imageView, "scaleX", 1.03f, 1.15f);
            scaleX.setDuration(10_000L);
            scaleX.setRepeatCount(ValueAnimator.INFINITE);
            scaleX.setRepeatMode(ValueAnimator.REVERSE);
            scaleX.setInterpolator(linear);

            ObjectAnimator scaleY = ObjectAnimator.ofFloat(imageView, "scaleY", 1.03f, 1.15f);
            scaleY.setDuration(10_000L);
            scaleY.setRepeatCount(ValueAnimator.INFINITE);
            scaleY.setRepeatMode(ValueAnimator.REVERSE);
            scaleY.setInterpolator(linear);

            ObjectAnimator transX = ObjectAnimator.ofFloat(imageView, "translationX", -20f, 20f);
            transX.setDuration(7_500L);
            transX.setRepeatCount(ValueAnimator.INFINITE);
            transX.setRepeatMode(ValueAnimator.REVERSE);
            transX.setInterpolator(linear);

            ObjectAnimator transY = ObjectAnimator.ofFloat(imageView, "translationY", 14f, -14f);
            transY.setDuration(8_500L);
            transY.setRepeatCount(ValueAnimator.INFINITE);
            transY.setRepeatMode(ValueAnimator.REVERSE);
            transY.setInterpolator(linear);

            animatorSet = new AnimatorSet();
            animatorSet.playTogether(scaleX, scaleY, transX, transY);
        }

        /**
         * Libère les animateurs lors de la destruction de la vue du Fragment.
         */
        public void release() {
            isAnimating = false;
            imageView.animate().cancel();
            if (animatorSet != null) {
                animatorSet.cancel();
                animatorSet = null;
            }
        }
    }
}
