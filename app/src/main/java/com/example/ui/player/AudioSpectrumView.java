package com.example.ui.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import com.example.R;
import java.util.ArrayList;
import java.util.List;

/**
 * Vue personnalisée dessinant le spectre audio animé (28 barres arrondies avec dégradé vertical)
 * synchronisé à la narration du lecteur audio-visuel.
 */
public class AudioSpectrumView extends View {

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Float> bands = new ArrayList<>();
    private boolean playing = false;
    @ColorInt
    private int accentColor;

    public AudioSpectrumView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public AudioSpectrumView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AudioSpectrumView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(@NonNull Context context) {
        accentColor = ContextCompat.getColor(context, R.color.discover_lavender);
        for (int i = 0; i < AudioPlaybackManager.BAND_COUNT; i++) {
            bands.add(0.08f);
        }
    }

    /**
     * Met à jour les niveaux spectraux, l'état de lecture et la couleur d'accentuation dynamique.
     */
    public void updateSpectrum(
            @Nullable List<Float> newBands,
            boolean isPlaying,
            @ColorInt int accentColor
    ) {
        this.playing = isPlaying;
        this.accentColor = accentColor;
        this.bands.clear();
        if (newBands != null && !newBands.isEmpty()) {
            this.bands.addAll(newBands);
        } else {
            for (int i = 0; i < AudioPlaybackManager.BAND_COUNT; i++) {
                this.bands.add(0.08f);
            }
        }
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (width <= 0f || height <= 0f || bands.isEmpty()) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float spacingPx = 4f * density;
        float minBarWidthPx = 2f * density;
        float minBarHeightPx = 4f * density;

        int count = bands.size();
        float totalSpacing = (count - 1) * spacingPx;
        float barWidth = Math.max(minBarWidthPx, (width - totalSpacing) / count);
        float cornerRadius = barWidth / 2f;
        float centerY = height / 2f;

        int topColor = ColorUtils.setAlphaComponent(accentColor, Math.round(255 * 0.95f));
        int bottomColor = ColorUtils.setAlphaComponent(accentColor, Math.round(255 * 0.45f));

        for (int index = 0; index < count; index++) {
            float rawLevel = bands.get(index);
            float level = playing ? Math.max(0.10f, Math.min(1.0f, rawLevel)) : 0.10f;
            float barHeight = Math.max(minBarHeightPx, height * level);
            float left = index * (barWidth + spacingPx);
            float top = centerY - barHeight / 2f;
            float bottom = top + barHeight;

            barPaint.setShader(new LinearGradient(
                    left, top, left, bottom,
                    topColor, bottomColor,
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRoundRect(left, top, left + barWidth, bottom, cornerRadius, cornerRadius, barPaint);
        }
    }
}
