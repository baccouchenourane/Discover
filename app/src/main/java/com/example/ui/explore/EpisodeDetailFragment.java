package com.example.ui.explore;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.bumptech.glide.Glide;
import com.example.R;
import com.example.adapter.VisualTimelineAdapter;
import com.example.data.model.Episode;
import com.example.data.model.EpisodeWithVisuals;
import com.example.data.model.VisualResource;
import com.example.databinding.FragmentEpisodeDetailBinding;
import com.example.ui.DiscoverViewModel;
import com.example.utils.FormatUtils;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fiche détaillée d'un épisode présentant ses métadonnées, les boutons d'action
 * (écoute/reprise, galerie, assistant IA) et la chronologie complète des visuels synchronisés.
 */
public class EpisodeDetailFragment extends Fragment {

    private static final String ARG_EPISODE_ID = "arg_episode_id";

    @Nullable
    private FragmentEpisodeDetailBinding binding;
    private DiscoverViewModel discoverViewModel;
    private VisualTimelineAdapter timelineAdapter;

    private long episodeId = -1L;
    @Nullable
    private Episode currentEpisode;
    @NonNull
    private List<VisualResource> currentVisuals = Collections.emptyList();
    private boolean isFavorite = false;
    private int savedPositionSeconds = 0;

    /**
     * Fabrique une instance configurée pour afficher la fiche de l'épisode {@code episodeId}.
     */
    @NonNull
    public static EpisodeDetailFragment newInstance(long episodeId) {
        EpisodeDetailFragment fragment = new EpisodeDetailFragment();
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
        binding = FragmentEpisodeDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        discoverViewModel = new ViewModelProvider(requireActivity()).get(DiscoverViewModel.class);

        setupRecyclerView();
        setupListeners();
        observeData();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void setupRecyclerView() {
        if (binding == null) {
            return;
        }
        timelineAdapter = new VisualTimelineAdapter(new VisualTimelineAdapter.OnTimelineClickListener() {
            @Override
            public void onInspectVisual(@NonNull VisualResource visual) {
                discoverViewModel.inspectVisual(visual);
            }

            @Override
            public void onJumpToVisual(@NonNull VisualResource visual) {
                discoverViewModel.jumpToVisualTimestamp(visual);
            }
        });
        binding.detailTimelineRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.detailTimelineRecycler.setAdapter(timelineAdapter);
    }

    private void setupListeners() {
        if (binding == null) {
            return;
        }
        binding.detailBackButton.setOnClickListener(v -> discoverViewModel.navigateBack());
        binding.detailFavoriteButton.setOnClickListener(v -> {
            if (currentEpisode != null) {
                discoverViewModel.toggleFavorite(currentEpisode.id);
            }
        });
        binding.detailPlayButton.setOnClickListener(v -> {
            if (currentEpisode != null) {
                discoverViewModel.playEpisode(currentEpisode, true);
            }
        });
        binding.detailGalleryButton.setOnClickListener(v ->
                discoverViewModel.navigateToGallery(episodeId)
        );
        binding.detailSeeAllVisualsButton.setOnClickListener(v ->
                discoverViewModel.navigateToGallery(episodeId)
        );
        binding.detailAskAiButton.setOnClickListener(v -> {
            if (currentEpisode != null) {
                discoverViewModel.openEpisodeChat(currentEpisode);
            }
        });
    }

    private void observeData() {
        discoverViewModel.getEpisodeWithVisuals(episodeId).observe(getViewLifecycleOwner(), data -> {
            if (data == null) {
                if (binding != null) {
                    binding.detailLoadingView.setVisibility(View.VISIBLE);
                    binding.detailScrollView.setVisibility(View.GONE);
                }
                return;
            }
            applyEpisodeWithVisuals(data);
        });

        discoverViewModel.getFavoriteEpisodeIds().observe(getViewLifecycleOwner(), ids -> {
            isFavorite = ids != null && ids.contains(episodeId);
            updateFavoriteIcon();
        });

        discoverViewModel.getProgressMap().observe(getViewLifecycleOwner(), map -> {
            Integer pos = map != null ? map.get(episodeId) : null;
            savedPositionSeconds = pos != null ? pos : 0;
            updatePlayButtonLabel();
        });
    }

    private void applyEpisodeWithVisuals(@NonNull EpisodeWithVisuals data) {
        if (binding == null) {
            return;
        }
        Episode episode = data.episode;
        List<VisualResource> visuals = data.getSortedVisuals();
        boolean isNewEpisode = currentEpisode == null || currentEpisode.id != episode.id;
        currentEpisode = episode;
        currentVisuals = visuals;

        binding.detailLoadingView.setVisibility(View.GONE);
        binding.detailScrollView.setVisibility(View.VISIBLE);

        if (isNewEpisode) {
            int coverRes = FormatUtils.resolveDrawableId(requireContext(), episode.cover_path);
            if (coverRes != 0) {
                Glide.with(binding.detailHeroCoverImage)
                        .load(coverRes)
                        .centerCrop()
                        .into(binding.detailHeroCoverImage);
            }
            binding.detailHeroCoverImage.setContentDescription(episode.title);
        }

        binding.detailCategoryText.setText(episode.category);
        binding.detailCategoryRocket.setVisibility(
                "NASA".equalsIgnoreCase(episode.category) ? View.VISIBLE : View.GONE
        );
        binding.detailLevelText.setText(episode.level);
        binding.detailDurationText.setText(FormatUtils.formatDurationMinutes(episode.duration));
        binding.detailVisualCountText.setText(visuals.size() + " visuels");
        binding.detailSeeAllVisualsButton.setText("Voir tout (" + visuals.size() + ") >");

        binding.detailTitleText.setText(episode.title);
        binding.detailDescriptionText.setText(episode.description);

        if (!episode.source.trim().isEmpty()) {
            binding.detailSourceText.setVisibility(View.VISIBLE);
            binding.detailSourceText.setText("Source : " + episode.source);
        } else {
            binding.detailSourceText.setVisibility(View.GONE);
        }

        populateTags(episode.tags);
        timelineAdapter.submitList(currentVisuals);
        updateFavoriteIcon();
        updatePlayButtonLabel();
    }

    private void populateTags(@NonNull String rawTags) {
        if (binding == null) {
            return;
        }
        binding.detailTagsChipGroup.removeAllViews();
        String[] parts = rawTags.split(",");
        float density = getResources().getDisplayMetrics().density;
        int padH = Math.round(8f * density);
        int padV = Math.round(4f * density);
        int textColor = ContextCompat.getColor(requireContext(), R.color.discover_text_muted);

        for (String part : parts) {
            String tag = part.trim();
            if (tag.isEmpty()) {
                continue;
            }
            TextView tagView = new TextView(requireContext());
            tagView.setText("#" + tag);
            tagView.setTextSize(12f);
            tagView.setTextColor(textColor);
            tagView.setBackgroundResource(R.drawable.bg_tag_border);
            tagView.setPadding(padH, padV, padH, padV);
            binding.detailTagsChipGroup.addView(tagView);
        }
    }

    private void updateFavoriteIcon() {
        if (binding == null) {
            return;
        }
        binding.detailFavoriteButton.setImageResource(
                isFavorite ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_border
        );
        binding.detailFavoriteButton.setContentDescription(
                isFavorite ? "Retirer des favoris" : "Ajouter aux favoris"
        );
        int tint = ContextCompat.getColor(
                requireContext(),
                isFavorite ? R.color.discover_lavender : R.color.discover_text_primary
        );
        ImageViewCompat.setImageTintList(binding.detailFavoriteButton, ColorStateList.valueOf(tint));
    }

    private void updatePlayButtonLabel() {
        if (binding == null) {
            return;
        }
        if (savedPositionSeconds > 0) {
            binding.detailPlayButton.setText(
                    "Reprendre (" + FormatUtils.formatSeconds(savedPositionSeconds) + ")"
            );
        } else {
            binding.detailPlayButton.setText(R.string.detail_listen_button);
        }
    }
}
