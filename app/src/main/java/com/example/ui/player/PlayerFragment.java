package com.example.ui.player;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.R;
import com.example.adapter.PlayerVisualNoteAdapter;
import com.example.adapter.PlayerVisualThumbAdapter;
import com.example.data.model.Episode;
import com.example.data.model.TranscriptSegment;
import com.example.data.model.VisualResource;
import com.example.databinding.FragmentPlayerBinding;
import com.example.ui.DiscoverViewModel;
import com.example.utils.FormatUtils;
import com.google.android.material.slider.Slider;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Lecteur audio-visuel immersif synchronisant l'image active (effet Ken Burns),
 * la palette dynamique extraite par {@link androidx.palette.graphics.Palette}, le spectre vocal,
 * les sous-titres karaoké, les notes documentaires et le mode Immersion plein écran.
 */
public class PlayerFragment extends Fragment {

    private static final String ARG_EPISODE_ID = "arg_episode_id";

    @Nullable
    private FragmentPlayerBinding binding;
    private DiscoverViewModel discoverViewModel;
    private AudioPlaybackManager playbackManager;

    private PlayerVisualThumbAdapter thumbAdapter;
    private PlayerVisualNoteAdapter noteAdapter;
    @Nullable
    private DynamicPaletteHelper.KenBurnsController normalKenBurnsController;
    @Nullable
    private DynamicPaletteHelper.KenBurnsController immersiveKenBurnsController;

    private long episodeId = -1L;
    private int selectedPlayerTab = 0;
    private boolean isImmersiveMode = false;
    private boolean isDraggingNormalSlider = false;
    private boolean isDraggingImmersiveSlider = false;
    private boolean isFavorite = false;

    @Nullable
    private Episode currentEpisode;
    @NonNull
    private List<VisualResource> currentVisuals = Collections.emptyList();
    @NonNull
    private List<TranscriptSegment> transcriptSegments = Collections.emptyList();
    @Nullable
    private String lastPaletteImageRes = null;
    @NonNull
    private DynamicPaletteHelper.PaletteColors currentPalette;

    private final OnBackPressedCallback immersiveBackCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            if (isImmersiveMode) {
                setImmersiveMode(false);
            }
        }
    };

    /**
     * Crée une instance du lecteur audio-visuel pour l'épisode {@code episodeId}.
     */
    @NonNull
    public static PlayerFragment newInstance(long episodeId) {
        PlayerFragment fragment = new PlayerFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            episodeId = getArguments().getLong(ARG_EPISODE_ID, -1L);
        }
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentPlayerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        discoverViewModel = new ViewModelProvider(requireActivity()).get(DiscoverViewModel.class);
        playbackManager = discoverViewModel.getPlaybackManager();
        currentPalette = DynamicPaletteHelper.defaultPalette(requireContext());

        requireActivity().getOnBackPressedDispatcher().addCallback(
                getViewLifecycleOwner(),
                immersiveBackCallback
        );

        normalKenBurnsController = new DynamicPaletteHelper.KenBurnsController(binding.playerKenBurnsImage);
        immersiveKenBurnsController = new DynamicPaletteHelper.KenBurnsController(binding.immersiveKenBurnsImage);

        setupRecyclerViews();
        setupListeners();
        observePlaybackAndData();

        discoverViewModel.ensureEpisodeLoadedForPlayer(episodeId);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (normalKenBurnsController != null) {
            normalKenBurnsController.release();
            normalKenBurnsController = null;
        }
        if (immersiveKenBurnsController != null) {
            immersiveKenBurnsController.release();
            immersiveKenBurnsController = null;
        }
        binding = null;
    }

    private void setupRecyclerViews() {
        if (binding == null) {
            return;
        }
        thumbAdapter = new PlayerVisualThumbAdapter(visual ->
                discoverViewModel.jumpToVisualTimestamp(visual)
        );
        binding.playerThumbsRecycler.setLayoutManager(
                new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
        );
        binding.playerThumbsRecycler.setAdapter(thumbAdapter);

        noteAdapter = new PlayerVisualNoteAdapter(visual ->
                discoverViewModel.jumpToVisualTimestamp(visual)
        );
        binding.playerNotesRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.playerNotesRecycler.setAdapter(noteAdapter);
    }

    private void setupListeners() {
        if (binding == null) {
            return;
        }
        binding.playerBackButton.setOnClickListener(v -> discoverViewModel.navigateBack());
        binding.playerFavoriteButton.setOnClickListener(v -> {
            if (currentEpisode != null) {
                discoverViewModel.toggleFavorite(currentEpisode.id);
            }
        });
        binding.playerGalleryButton.setOnClickListener(v -> {
            if (currentEpisode != null) {
                discoverViewModel.navigateToGallery(currentEpisode.id);
            }
        });

        View.OnClickListener inspectListener = v -> {
            VisualResource active = playbackManager.getActiveVisual().getValue();
            boolean showingCover = Boolean.TRUE.equals(playbackManager.getIsShowingCover().getValue());
            if (!showingCover && active != null) {
                discoverViewModel.inspectVisual(active);
            }
        };
        binding.playerVisualCard.setOnClickListener(inspectListener);
        binding.playerInspectVisualButton.setOnClickListener(inspectListener);

        binding.playerTopImmersionButton.setOnClickListener(v -> setImmersiveMode(true));
        binding.playerImmersionPill.setOnClickListener(v -> setImmersiveMode(true));
        binding.immersiveExitButton.setOnClickListener(v -> setImmersiveMode(false));

        View.OnClickListener askAiListener = v -> {
            if (currentEpisode != null) {
                discoverViewModel.openEpisodeChat(currentEpisode);
            }
        };
        binding.playerAskAiPill.setOnClickListener(askAiListener);
        binding.immersiveAskAiButton.setOnClickListener(askAiListener);

        binding.playerTabImages.setOnClickListener(v -> selectPlayerTab(0));
        binding.playerTabNotes.setOnClickListener(v -> selectPlayerTab(1));

        binding.playerRewind10Button.setOnClickListener(v -> playbackManager.seekRelative(-10));
        binding.playerForward10Button.setOnClickListener(v -> playbackManager.seekRelative(10));
        binding.playerPlayPauseButton.setOnClickListener(v -> playbackManager.togglePlayPause());

        binding.immersiveReplayButton.setOnClickListener(v -> playbackManager.seekRelative(-10));
        binding.immersiveForwardButton.setOnClickListener(v -> playbackManager.seekRelative(10));
        binding.immersivePlayPauseButton.setOnClickListener(v -> playbackManager.togglePlayPause());

        binding.playerSpeed10x.setOnClickListener(v -> playbackManager.setSpeed(1.0f));
        binding.playerSpeed125x.setOnClickListener(v -> playbackManager.setSpeed(1.25f));
        binding.playerSpeed15x.setOnClickListener(v -> playbackManager.setSpeed(1.5f));
        binding.playerTtsToggleButton.setOnClickListener(v -> playbackManager.toggleTts());

        setupSliderListeners(binding.playerProgressSlider, true);
        setupSliderListeners(binding.immersiveProgressSlider, false);
    }

    private void setupSliderListeners(@NonNull Slider slider, boolean isNormalSlider) {
        slider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(@NonNull Slider s) {
                if (isNormalSlider) {
                    isDraggingNormalSlider = true;
                } else {
                    isDraggingImmersiveSlider = true;
                }
            }

            @Override
            public void onStopTrackingTouch(@NonNull Slider s) {
                if (isNormalSlider) {
                    isDraggingNormalSlider = false;
                } else {
                    isDraggingImmersiveSlider = false;
                }
                playbackManager.seekToSeconds(Math.round(s.getValue()));
            }
        });

        slider.addOnChangeListener((s, value, fromUser) -> {
            if (fromUser && binding != null) {
                String formatted = FormatUtils.formatSeconds(Math.round(value));
                if (isNormalSlider) {
                    binding.playerCurrentTimeText.setText(formatted);
                } else {
                    binding.immersiveCurrentTimeText.setText(formatted);
                }
            }
        });
    }

    private void observePlaybackAndData() {
        playbackManager.getCurrentEpisode().observe(getViewLifecycleOwner(), ep -> {
            currentEpisode = ep;
            if (ep == null) {
                if (binding != null) {
                    binding.playerLoadingView.setVisibility(View.VISIBLE);
                    binding.playerScrollView.setVisibility(View.GONE);
                }
                return;
            }
            transcriptSegments = discoverViewModel.getTranscriptForEpisode(ep.id);
            if (binding != null) {
                binding.playerLoadingView.setVisibility(View.GONE);
                binding.playerScrollView.setVisibility(View.VISIBLE);
            }
            refreshAllUi();
        });

        playbackManager.getVisuals().observe(getViewLifecycleOwner(), list -> {
            currentVisuals = list != null ? list : Collections.emptyList();
            thumbAdapter.submitList(currentVisuals);
            noteAdapter.submitList(currentVisuals);
            refreshActiveVisualUi();
        });

        playbackManager.getIsPlaying().observe(getViewLifecycleOwner(), unused -> {
            refreshPlaybackControlsUi();
            refreshActiveVisualUi();
            refreshSpectrumUi();
        });

        playbackManager.getCurrentPositionSeconds().observe(getViewLifecycleOwner(), unused ->
                refreshSliderUi()
        );
        playbackManager.getDurationSeconds().observe(getViewLifecycleOwner(), unused ->
                refreshSliderUi()
        );
        playbackManager.getCurrentPositionMs().observe(getViewLifecycleOwner(), unused ->
                refreshKaraokeUi()
        );
        playbackManager.getActiveTranscriptIndex().observe(getViewLifecycleOwner(), unused ->
                refreshKaraokeUi()
        );
        playbackManager.getActiveSpokenCharIndex().observe(getViewLifecycleOwner(), unused ->
                refreshKaraokeUi()
        );
        playbackManager.getActiveVisual().observe(getViewLifecycleOwner(), unused ->
                refreshActiveVisualUi()
        );
        playbackManager.getIsShowingCover().observe(getViewLifecycleOwner(), unused ->
                refreshActiveVisualUi()
        );
        playbackManager.getPlaybackSpeed().observe(getViewLifecycleOwner(), unused ->
                refreshSpeedAndTtsUi()
        );
        playbackManager.getTtsEnabled().observe(getViewLifecycleOwner(), unused ->
                refreshSpeedAndTtsUi()
        );
        playbackManager.getIsRealAudioTrack().observe(getViewLifecycleOwner(), unused ->
                refreshSpeedAndTtsUi()
        );
        playbackManager.getAudioBands().observe(getViewLifecycleOwner(), unused ->
                refreshSpectrumUi()
        );

        discoverViewModel.getFavoriteEpisodeIds().observe(getViewLifecycleOwner(), ids -> {
            if (currentEpisode != null && ids != null) {
                isFavorite = ids.contains(currentEpisode.id);
            } else {
                isFavorite = ids != null && ids.contains(episodeId);
            }
            refreshFavoriteButtonUi();
        });
    }

    private void refreshAllUi() {
        if (binding == null || currentEpisode == null) {
            return;
        }
        binding.playerTitleText.setText(currentEpisode.title);
        binding.playerSubtitleText.setText("Visual Storytelling • " + currentEpisode.category);
        binding.immersiveEpisodeTitle.setText(currentEpisode.title);

        binding.playerNotesLevelBadge.setText(currentEpisode.level);
        binding.playerNotesEpisodeDesc.setText(currentEpisode.description);
        if (!currentEpisode.source.trim().isEmpty()) {
            binding.playerNotesEpisodeSource.setVisibility(View.VISIBLE);
            binding.playerNotesEpisodeSource.setText("Source : " + currentEpisode.source);
        } else {
            binding.playerNotesEpisodeSource.setVisibility(View.GONE);
        }
        populateNotesTags(currentEpisode.tags);

        refreshFavoriteButtonUi();
        refreshActiveVisualUi();
        refreshPlaybackControlsUi();
        refreshSliderUi();
        refreshSpeedAndTtsUi();
        refreshKaraokeUi();
        refreshSpectrumUi();
        selectPlayerTab(selectedPlayerTab);
    }

    private void setImmersiveMode(boolean enabled) {
        isImmersiveMode = enabled;
        immersiveBackCallback.setEnabled(enabled);
        if (binding == null) {
            return;
        }
        binding.immersiveOverlayContainer.setVisibility(enabled ? View.VISIBLE : View.GONE);
        refreshActiveVisualUi();
        refreshKaraokeUi();
        refreshSpectrumUi();
        refreshSliderUi();
    }

    private void selectPlayerTab(int tabIndex) {
        selectedPlayerTab = tabIndex;
        if (binding == null) {
            return;
        }
        boolean isImages = tabIndex == 0;
        binding.playerImagesTabContainer.setVisibility(isImages ? View.VISIBLE : View.GONE);
        binding.playerNotesTabContainer.setVisibility(isImages ? View.GONE : View.VISIBLE);

        int accent = currentPalette.accentColor;
        int darkBg = ContextCompat.getColor(requireContext(), R.color.discover_background);
        int textSecondary = ContextCompat.getColor(requireContext(), R.color.discover_text_secondary);

        float density = getResources().getDisplayMetrics().density;
        GradientDrawable activePill = new GradientDrawable();
        activePill.setCornerRadius(18f * density);
        activePill.setColor(accent);

        binding.playerTabImages.setBackground(isImages ? activePill : null);
        binding.playerTabImages.setTextColor(isImages ? darkBg : textSecondary);

        binding.playerTabNotes.setBackground(!isImages ? activePill : null);
        binding.playerTabNotes.setTextColor(!isImages ? darkBg : textSecondary);
    }

    private void refreshActiveVisualUi() {
        if (binding == null || currentEpisode == null) {
            return;
        }
        boolean isPlaying = Boolean.TRUE.equals(playbackManager.getIsPlaying().getValue());
        boolean showingCover = Boolean.TRUE.equals(playbackManager.getIsShowingCover().getValue());
        VisualResource activeVisual = playbackManager.getActiveVisual().getValue();

        String activeImageRes = (showingCover || activeVisual == null)
                ? currentEpisode.cover_path
                : activeVisual.file_path;

        // Mise à jour Ken Burns (viewport normal et viewport immersion)
        if (normalKenBurnsController != null) {
            normalKenBurnsController.bind(activeImageRes, isPlaying);
        }
        if (immersiveKenBurnsController != null) {
            immersiveKenBurnsController.bind(activeImageRes, isPlaying && isImmersiveMode);
        }

        // Extraction asynchrone de la palette dynamique lorsque le visuel change
        if (!activeImageRes.equals(lastPaletteImageRes)) {
            lastPaletteImageRes = activeImageRes;
            int backdropResId = FormatUtils.resolveDrawableId(requireContext(), activeImageRes);
            if (backdropResId != 0) {
                Glide.with(binding.immersiveBackdropImage)
                        .load(backdropResId)
                        .centerCrop()
                        .into(binding.immersiveBackdropImage);
            }
            DynamicPaletteHelper.extractPaletteAsync(requireContext(), activeImageRes, (resName, palette) -> {
                if (binding == null || !resName.equals(lastPaletteImageRes)) {
                    return;
                }
                currentPalette = palette;
                applyDynamicPalette();
            });
        }

        // Badges & carte d'informations sous le carrousel
        if (showingCover || activeVisual == null) {
            binding.playerVisualBadgeText.setText("COUVERTURE • DÉBUT DU RÉCIT");
            binding.playerInspectVisualButton.setVisibility(View.GONE);
            binding.immersiveVisualCaption.setText("Ouverture • " + currentEpisode.category);

            binding.playerActiveInfoTitle.setText(currentEpisode.title);
            binding.playerActiveInfoDesc.setText(currentEpisode.description);
            binding.playerActiveInfoType.setVisibility(View.GONE);
            binding.playerActiveInfoCoverHint.setVisibility(View.VISIBLE);
            binding.playerActiveInfoSourceRow.setVisibility(View.GONE);
        } else {
            binding.playerVisualBadgeText.setText(
                    "VISUEL (" + FormatUtils.formatSeconds(activeVisual.timestamp) + ")"
            );
            binding.playerInspectVisualButton.setVisibility(View.VISIBLE);
            binding.immersiveVisualCaption.setText(
                    FormatUtils.formatSeconds(activeVisual.timestamp) + " • " + activeVisual.title
            );

            binding.playerActiveInfoTitle.setText(activeVisual.title);
            binding.playerActiveInfoDesc.setText(activeVisual.description);
            binding.playerActiveInfoType.setVisibility(View.VISIBLE);
            binding.playerActiveInfoType.setText(capitalizeFirst(activeVisual.type));
            binding.playerActiveInfoCoverHint.setVisibility(View.GONE);
            binding.playerActiveInfoSourceRow.setVisibility(View.VISIBLE);
            binding.playerActiveInfoSourceText.setText("Source : " + activeVisual.source);
        }

        Long highlightedId = (!showingCover && activeVisual != null) ? activeVisual.id : null;
        thumbAdapter.setHighlightState(highlightedId, currentPalette.accentColor);
        noteAdapter.setHighlightState(highlightedId, currentPalette.accentColor);
    }

    private void applyDynamicPalette() {
        if (binding == null) {
            return;
        }
        @ColorInt int accent = currentPalette.accentColor;
        @ColorInt int darkBg = currentPalette.darkBackgroundColor;
        @ColorInt int surfaceTint = currentPalette.surfaceTintColor;
        @ColorInt int baseBg = ContextCompat.getColor(requireContext(), R.color.discover_background);

        // Dégradés de fond adaptés à la palette extraite
        GradientDrawable normalBgGradient = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{darkBg, baseBg, baseBg}
        );
        binding.playerRootContainer.setBackground(normalBgGradient);

        GradientDrawable immersiveGradient = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{
                        ColorUtils.setAlphaComponent(darkBg, Math.round(255 * 0.72f)),
                        ColorUtils.setAlphaComponent(surfaceTint, Math.round(255 * 0.62f)),
                        ColorUtils.setAlphaComponent(baseBg, Math.round(255 * 0.94f))
                }
        );
        binding.immersiveTintOverlay.setBackground(immersiveGradient);

        binding.playerSubtitleText.setTextColor(accent);
        ImageViewCompat.setImageTintList(binding.playerGalleryButton, ColorStateList.valueOf(accent));

        binding.playerVisualCard.setStrokeColor(ColorUtils.setAlphaComponent(accent, Math.round(255 * 0.45f)));
        binding.immersiveVisualCard.setStrokeColor(ColorUtils.setAlphaComponent(accent, Math.round(255 * 0.65f)));
        binding.playerVisualBadgeText.setTextColor(accent);

        binding.playerTopImmersionButton.setBackground(createCircleDrawable(accent));
        binding.playerPlayPauseButton.setBackground(createCircleDrawable(accent));
        binding.immersivePlayPauseButton.setBackground(createCircleDrawable(accent));

        binding.playerAskAiPill.setCardBackgroundColor(ColorUtils.setAlphaComponent(accent, Math.round(255 * 0.14f)));
        binding.playerAskAiPill.setStrokeColor(ColorUtils.setAlphaComponent(accent, Math.round(255 * 0.55f)));
        ImageViewCompat.setImageTintList(binding.playerAskAiIcon, ColorStateList.valueOf(accent));
        ImageViewCompat.setImageTintList(binding.playerImmersionIcon, ColorStateList.valueOf(accent));
        ImageViewCompat.setImageTintList(binding.immersiveAskAiButton, ColorStateList.valueOf(accent));

        binding.playerWaveformCard.setStrokeColor(ColorUtils.setAlphaComponent(accent, Math.round(255 * 0.35f)));
        ImageViewCompat.setImageTintList(binding.playerWaveformIcon, ColorStateList.valueOf(accent));
        ImageViewCompat.setImageTintList(binding.immersiveWaveformIcon, ColorStateList.valueOf(accent));

        ImageViewCompat.setImageTintList(binding.playerKaraokeIcon, ColorStateList.valueOf(accent));
        ImageViewCompat.setImageTintList(binding.immersiveKaraokeIcon, ColorStateList.valueOf(accent));
        binding.playerKaraokeLabel.setTextColor(accent);
        binding.immersiveKaraokeLabel.setTextColor(accent);
        binding.immersiveModeLabel.setTextColor(accent);

        binding.playerActiveInfoType.setTextColor(accent);
        binding.playerActiveInfoCoverHint.setTextColor(accent);
        ImageViewCompat.setImageTintList(binding.playerActiveInfoSourceIcon, ColorStateList.valueOf(accent));
        binding.playerNotesLevelBadge.setTextColor(accent);
        binding.playerNotesEpisodeSource.setTextColor(accent);

        ColorStateList accentList = ColorStateList.valueOf(accent);
        binding.playerProgressSlider.setThumbTintList(accentList);
        binding.playerProgressSlider.setTrackActiveTintList(accentList);
        binding.playerCurrentTimeText.setTextColor(accent);

        binding.immersiveProgressSlider.setThumbTintList(accentList);
        binding.immersiveProgressSlider.setTrackActiveTintList(accentList);
        binding.immersiveCurrentTimeText.setTextColor(accent);

        selectPlayerTab(selectedPlayerTab);
        refreshFavoriteButtonUi();
        refreshSpeedAndTtsUi();
        refreshKaraokeUi();
        refreshSpectrumUi();

        boolean showingCover = Boolean.TRUE.equals(playbackManager.getIsShowingCover().getValue());
        VisualResource activeVisual = playbackManager.getActiveVisual().getValue();
        Long highlightedId = (!showingCover && activeVisual != null) ? activeVisual.id : null;
        thumbAdapter.setHighlightState(highlightedId, accent);
        noteAdapter.setHighlightState(highlightedId, accent);
    }

    private void refreshFavoriteButtonUi() {
        if (binding == null) {
            return;
        }
        binding.playerFavoriteButton.setImageResource(
                isFavorite ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_border
        );
        binding.playerFavoriteButton.setContentDescription(
                isFavorite ? "Retirer des favoris" : "Ajouter aux favoris"
        );
        int tint = isFavorite
                ? currentPalette.accentColor
                : ContextCompat.getColor(requireContext(), R.color.discover_text_primary);
        ImageViewCompat.setImageTintList(binding.playerFavoriteButton, ColorStateList.valueOf(tint));
    }

    private void refreshPlaybackControlsUi() {
        if (binding == null) {
            return;
        }
        boolean isPlaying = Boolean.TRUE.equals(playbackManager.getIsPlaying().getValue());
        int iconRes = isPlaying ? R.drawable.ic_pause : R.drawable.ic_play_arrow;
        String desc = isPlaying ? "Pause" : "Lecture";

        binding.playerPlayPauseButton.setImageResource(iconRes);
        binding.playerPlayPauseButton.setContentDescription(desc);
        binding.immersivePlayPauseButton.setImageResource(iconRes);
        binding.immersivePlayPauseButton.setContentDescription(desc);

        String waveStatus = isPlaying ? "Narration audio en cours" : "Lecture en pause";
        binding.playerWaveformStatusText.setText(waveStatus);
        binding.immersiveWaveformStatus.setText(waveStatus);
    }

    private void refreshSliderUi() {
        if (binding == null) {
            return;
        }
        Integer posObj = playbackManager.getCurrentPositionSeconds().getValue();
        Integer durObj = playbackManager.getDurationSeconds().getValue();
        int posSec = posObj != null ? posObj : 0;
        int durSec = durObj != null ? durObj : (currentEpisode != null ? currentEpisode.duration : 0);
        float maxSlider = Math.max(1f, durSec);
        float clampedPos = Math.max(0f, Math.min(maxSlider, posSec));

        binding.playerDurationText.setText(FormatUtils.formatSeconds(durSec));
        binding.immersiveDurationText.setText(FormatUtils.formatSeconds(durSec));

        if (!isDraggingNormalSlider) {
            binding.playerProgressSlider.setValueFrom(0f);
            binding.playerProgressSlider.setValueTo(maxSlider);
            binding.playerProgressSlider.setValue(clampedPos);
            binding.playerCurrentTimeText.setText(FormatUtils.formatSeconds(posSec));
        }

        if (!isDraggingImmersiveSlider) {
            binding.immersiveProgressSlider.setValueFrom(0f);
            binding.immersiveProgressSlider.setValueTo(maxSlider);
            binding.immersiveProgressSlider.setValue(clampedPos);
            binding.immersiveCurrentTimeText.setText(FormatUtils.formatSeconds(posSec));
        }
    }

    private void refreshSpectrumUi() {
        if (binding == null) {
            return;
        }
        boolean isPlaying = Boolean.TRUE.equals(playbackManager.getIsPlaying().getValue());
        List<Float> bands = playbackManager.getAudioBands().getValue();
        binding.playerSpectrumView.updateSpectrum(bands, isPlaying, currentPalette.accentColor);
        if (isImmersiveMode) {
            binding.immersiveSpectrumView.updateSpectrum(bands, isPlaying, currentPalette.accentColor);
        }
    }

    private void refreshKaraokeUi() {
        if (binding == null) {
            return;
        }
        if (transcriptSegments.isEmpty()) {
            binding.playerKaraokeCard.setVisibility(View.GONE);
            binding.immersiveKaraokeCard.setVisibility(View.GONE);
            return;
        }
        binding.playerKaraokeCard.setVisibility(View.VISIBLE);
        binding.immersiveKaraokeCard.setVisibility(View.VISIBLE);

        Long posMsObj = playbackManager.getCurrentPositionMs().getValue();
        long posMs = posMsObj != null ? posMsObj : 0L;
        int posSec = (int) (posMs / 1000L);

        int activeIdx = DynamicPaletteHelper.findActiveSegmentIndex(transcriptSegments, posSec);
        TranscriptSegment activeSegment = transcriptSegments.get(activeIdx);
        TranscriptSegment nextSegment = activeIdx + 1 < transcriptSegments.size()
                ? transcriptSegments.get(activeIdx + 1)
                : null;

        Integer activeTrackObj = playbackManager.getActiveTranscriptIndex().getValue();
        int activeTranscriptIdx = activeTrackObj != null ? activeTrackObj : -1;
        Integer spokenCharIdx = playbackManager.getActiveSpokenCharIndex().getValue();

        CharSequence highlighted = DynamicPaletteHelper.buildKaraokeText(
                requireContext(),
                activeSegment,
                activeIdx,
                posMs,
                activeTranscriptIdx,
                spokenCharIdx,
                currentPalette.accentColor
        );
        String rangeText = FormatUtils.formatSeconds(activeSegment.startSeconds)
                + " – "
                + FormatUtils.formatSeconds(activeSegment.endSeconds);

        binding.playerKaraokeRangeText.setText(rangeText);
        binding.playerKaraokeText.setText(highlighted);
        binding.immersiveKaraokeRange.setText(rangeText);
        binding.immersiveKaraokeText.setText(highlighted);

        if (nextSegment != null) {
            binding.playerKaraokeNextText.setVisibility(View.VISIBLE);
            binding.playerKaraokeNextText.setText(nextSegment.text);
            binding.immersiveKaraokeNextText.setVisibility(View.VISIBLE);
            binding.immersiveKaraokeNextText.setText(nextSegment.text);
        } else {
            binding.playerKaraokeNextText.setVisibility(View.GONE);
            binding.immersiveKaraokeNextText.setVisibility(View.GONE);
        }
    }

    private void refreshSpeedAndTtsUi() {
        if (binding == null) {
            return;
        }
        Float speedObj = playbackManager.getPlaybackSpeed().getValue();
        float speed = speedObj != null ? speedObj : 1.0f;
        int accent = currentPalette.accentColor;
        int darkBg = ContextCompat.getColor(requireContext(), R.color.discover_background);
        int mutedText = ContextCompat.getColor(requireContext(), R.color.discover_text_muted);

        applySpeedChipStyle(binding.playerSpeed10x, Math.abs(speed - 1.0f) < 0.05f, accent, darkBg, mutedText);
        applySpeedChipStyle(binding.playerSpeed125x, Math.abs(speed - 1.25f) < 0.05f, accent, darkBg, mutedText);
        applySpeedChipStyle(binding.playerSpeed15x, Math.abs(speed - 1.5f) < 0.05f, accent, darkBg, mutedText);

        boolean realTrack = Boolean.TRUE.equals(playbackManager.getIsRealAudioTrack().getValue());
        boolean ttsActive = Boolean.TRUE.equals(playbackManager.getTtsEnabled().getValue());

        if (realTrack) {
            binding.playerRealAudioBadge.setVisibility(View.VISIBLE);
            binding.playerTtsToggleButton.setVisibility(View.GONE);
            binding.playerRealAudioText.setTextColor(accent);
            ImageViewCompat.setImageTintList(binding.playerRealAudioIcon, ColorStateList.valueOf(accent));
        } else {
            binding.playerRealAudioBadge.setVisibility(View.GONE);
            binding.playerTtsToggleButton.setVisibility(View.VISIBLE);

            float density = getResources().getDisplayMetrics().density;
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(12f * density);
            if (ttsActive) {
                bg.setColor(ColorUtils.setAlphaComponent(accent, Math.round(255 * 0.2f)));
                bg.setStroke(Math.round(1f * density), accent);
            } else {
                bg.setColor(ContextCompat.getColor(requireContext(), R.color.discover_surface_container));
                bg.setStroke(
                        Math.round(1f * density),
                        ContextCompat.getColor(requireContext(), R.color.discover_border)
                );
            }
            binding.playerTtsToggleButton.setBackground(bg);
            binding.playerTtsIcon.setImageResource(
                    ttsActive ? R.drawable.ic_record_voice_over : R.drawable.ic_volume_off
            );
            int tint = ttsActive ? accent : mutedText;
            ImageViewCompat.setImageTintList(binding.playerTtsIcon, ColorStateList.valueOf(tint));
            binding.playerTtsLabel.setText(ttsActive ? "Voix active" : "Voix off");
            binding.playerTtsLabel.setTextColor(tint);
        }
    }

    private void applySpeedChipStyle(
            @NonNull TextView view,
            boolean selected,
            @ColorInt int accent,
            @ColorInt int darkBg,
            @ColorInt int mutedText
    ) {
        if (selected) {
            float density = getResources().getDisplayMetrics().density;
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(8f * density);
            bg.setColor(accent);
            view.setBackground(bg);
            view.setTextColor(darkBg);
        } else {
            view.setBackground(null);
            view.setTextColor(mutedText);
        }
    }

    private void populateNotesTags(@NonNull String rawTags) {
        if (binding == null) {
            return;
        }
        binding.playerNotesTagsGroup.removeAllViews();
        String[] parts = rawTags.split(",");
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(8f * density);
        int padV = Math.round(3f * density);
        int textColor = ContextCompat.getColor(requireContext(), R.color.discover_text_muted);

        for (String part : parts) {
            String tag = part.trim();
            if (tag.isEmpty()) {
                continue;
            }
            TextView chip = new TextView(requireContext());
            chip.setText("#" + tag);
            chip.setTextSize(12f);
            chip.setTextColor(textColor);
            chip.setBackgroundResource(R.drawable.bg_tag_border);
            chip.setPadding(padH, padV, padH, padV);
            binding.playerNotesTagsGroup.addView(chip);
        }
    }

    @NonNull
    private static GradientDrawable createCircleDrawable(@ColorInt int fillColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(fillColor);
        return drawable;
    }

    @NonNull
    private static String capitalizeFirst(@NonNull String value) {
        if (value.isEmpty()) {
            return value;
        }
        return value.substring(0, 1).toUpperCase(Locale.FRENCH) + value.substring(1);
    }
}
