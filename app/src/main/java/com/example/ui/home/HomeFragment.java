package com.example.ui.home;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.bumptech.glide.Glide;
import com.example.R;
import com.example.adapter.CategoryChipAdapter;
import com.example.adapter.EpisodeAdapter;
import com.example.adapter.RecommendationAdapter;
import com.example.data.model.Episode;
import com.example.data.repository.AuthSessionState;
import com.example.data.repository.UserPreferencesRepository;
import com.example.databinding.BottomSheetRecommendationsBinding;
import com.example.databinding.FragmentHomeBinding;
import com.example.ui.DiscoverTab;
import com.example.ui.DiscoverViewModel;
import com.example.ui.RecommendationUiState;
import com.example.ui.RecommendedEpisodeItem;
import com.example.ui.auth.AuthViewModel;
import com.example.utils.FormatUtils;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fragment de l'écran d'accueil DISCOVER :
 * en-tête de bienvenue, recherche instantanée, filtres par catégorie, reprise rapide,
 * carte vedette recommandée par l'IA et liste des épisodes filtrés.
 */
public class HomeFragment extends Fragment {

    private static final List<String> HOME_CATEGORIES = Arrays.asList(
            "Toutes", "NASA", "Sciences", "Psychologie", "Philosophie", "Culture générale"
    );

    private FragmentHomeBinding binding;
    private DiscoverViewModel discoverViewModel;
    private AuthViewModel authViewModel;

    private CategoryChipAdapter categoryAdapter;
    private EpisodeAdapter episodeAdapter;
    private boolean isSyncingSearchInput = false;

    @Nullable
    private BottomSheetDialog recommendationsSheetDialog;
    @Nullable
    private BottomSheetRecommendationsBinding sheetBinding;
    @Nullable
    private RecommendationAdapter sheetAdapter;

    public static HomeFragment newInstance() {
        return new HomeFragment();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ViewModelProvider provider = new ViewModelProvider(requireActivity());
        discoverViewModel = provider.get(DiscoverViewModel.class);
        authViewModel = provider.get(AuthViewModel.class);

        setupHeaderAndSearch();
        setupCategoryRecycler();
        setupEpisodesRecycler();
        setupRecommendationActions();
        observeViewModels();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (recommendationsSheetDialog != null && recommendationsSheetDialog.isShowing()) {
            recommendationsSheetDialog.dismiss();
        }
        recommendationsSheetDialog = null;
        sheetBinding = null;
        sheetAdapter = null;
        binding = null;
    }

    private void setupHeaderAndSearch() {
        binding.homeAboutButton.setOnClickListener(v -> showAboutDialog());
        binding.homeProfileButton.setOnClickListener(v -> discoverViewModel.setTab(DiscoverTab.PROFILE));

        binding.homeSearchEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!isSyncingSearchInput) {
                    discoverViewModel.setSearchQuery(s != null ? s.toString() : "");
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void setupCategoryRecycler() {
        String currentCat = discoverViewModel.getSelectedCategory().getValue();
        categoryAdapter = new CategoryChipAdapter(
                HOME_CATEGORIES,
                currentCat != null ? currentCat : "Toutes",
                category -> discoverViewModel.setCategory(category)
        );
        binding.homeCategoryRecycler.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        );
        binding.homeCategoryRecycler.setAdapter(categoryAdapter);
    }

    private void setupEpisodesRecycler() {
        episodeAdapter = new EpisodeAdapter(new EpisodeAdapter.OnEpisodeActionListener() {
            @Override
            public void onEpisodeClick(@NonNull Episode episode) {
                discoverViewModel.navigateToDetail(episode.id);
            }

            @Override
            public void onToggleFavorite(@NonNull Episode episode) {
                discoverViewModel.toggleFavorite(episode.id);
            }
        });
        binding.homeEpisodesRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.homeEpisodesRecycler.setAdapter(episodeAdapter);
    }

    private void setupRecommendationActions() {
        binding.homeRecsRefreshButton.setOnClickListener(v -> discoverViewModel.refreshRecommendations());
        binding.homeRecsRetryButton.setOnClickListener(v -> discoverViewModel.refreshRecommendations());
        binding.homeRecsSeeAllButton.setOnClickListener(v -> showRecommendationsBottomSheet());
    }

    private void observeViewModels() {
        discoverViewModel.getUserName().observe(getViewLifecycleOwner(), unused -> renderGreeting());
        authViewModel.getSessionState().observe(getViewLifecycleOwner(), unused -> renderGreeting());

        discoverViewModel.getSearchQuery().observe(getViewLifecycleOwner(), query -> {
            String safeQuery = query != null ? query : "";
            CharSequence currentText = binding.homeSearchEditText.getText();
            String existing = currentText != null ? currentText.toString() : "";
            if (!existing.equals(safeQuery)) {
                isSyncingSearchInput = true;
                binding.homeSearchEditText.setText(safeQuery);
                binding.homeSearchEditText.setSelection(safeQuery.length());
                isSyncingSearchInput = false;
            }
            renderHomeDynamicSections();
        });

        discoverViewModel.getSelectedCategory().observe(getViewLifecycleOwner(), category -> {
            String safeCategory = category != null ? category : "Toutes";
            categoryAdapter.setSelectedCategory(safeCategory);
            renderHomeDynamicSections();
        });

        discoverViewModel.getAllEpisodes().observe(getViewLifecycleOwner(), unused -> renderHomeDynamicSections());
        discoverViewModel.getProgressMap().observe(getViewLifecycleOwner(), unused -> renderResumeSection());
        discoverViewModel.getRecommendationState().observe(getViewLifecycleOwner(), unused -> renderFeaturedRecommendation());
        discoverViewModel.getPreferredTopics().observe(getViewLifecycleOwner(), unused -> {
            renderFeaturedRecommendation();
            updateSheetSubtitle();
        });

        discoverViewModel.getFavoriteEpisodeIds().observe(getViewLifecycleOwner(), favIds -> {
            Set<Long> safeFavs = favIds != null ? favIds : Collections.emptySet();
            episodeAdapter.setFavoriteIds(safeFavs);
            renderFeaturedFavoriteButton(safeFavs);
        });

        discoverViewModel.getFilteredEpisodes().observe(getViewLifecycleOwner(), episodes -> {
            List<Episode> safeList = episodes != null ? episodes : Collections.emptyList();
            episodeAdapter.submitList(safeList);
            renderFilteredHeaderAndEmpty(safeList.size());
        });
    }

    private void renderGreeting() {
        if (binding == null) {
            return;
        }
        String rawUserName = discoverViewModel.getUserName().getValue();
        String firstName = extractFirstName(rawUserName);
        if (firstName.isEmpty()) {
            AuthSessionState session = authViewModel.getSessionState().getValue();
            if (session instanceof AuthSessionState.Authenticated) {
                firstName = extractFirstName(((AuthSessionState.Authenticated) session).user.username);
            }
        }
        if (firstName.isEmpty()) {
            firstName = "explorateur";
        }
        binding.homeGreetingText.setText(getString(R.string.home_greeting_format, firstName));
    }

    @NonNull
    private static String extractFirstName(@Nullable String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        int spaceIdx = trimmed.indexOf(' ');
        return spaceIdx > 0 ? trimmed.substring(0, spaceIdx) : trimmed;
    }

    private void renderHomeDynamicSections() {
        renderResumeSection();
        renderFeaturedRecommendation();
        List<Episode> current = discoverViewModel.getFilteredEpisodes().getValue();
        renderFilteredHeaderAndEmpty(current != null ? current.size() : 0);
    }

    private void renderResumeSection() {
        if (binding == null) {
            return;
        }
        String query = discoverViewModel.getSearchQuery().getValue();
        String category = discoverViewModel.getSelectedCategory().getValue();
        boolean showHomeOverview = (query == null || query.isEmpty())
                && ("Toutes".equals(category) || category == null);

        if (!showHomeOverview) {
            binding.homeResumeSection.setVisibility(View.GONE);
            return;
        }

        List<Episode> allEpisodes = discoverViewModel.getAllEpisodes().getValue();
        Map<Long, Integer> progressMap = discoverViewModel.getProgressMap().getValue();
        if (allEpisodes == null || progressMap == null || progressMap.isEmpty()) {
            binding.homeResumeSection.setVisibility(View.GONE);
            return;
        }

        Episode inProgressEp = null;
        int inProgressSeconds = 0;
        for (Map.Entry<Long, Integer> entry : progressMap.entrySet()) {
            if (entry.getValue() != null && entry.getValue() > 0) {
                for (Episode candidate : allEpisodes) {
                    if (candidate.id == entry.getKey()) {
                        inProgressEp = candidate;
                        inProgressSeconds = entry.getValue();
                        break;
                    }
                }
            }
            if (inProgressEp != null) {
                break;
            }
        }

        if (inProgressEp == null) {
            binding.homeResumeSection.setVisibility(View.GONE);
            return;
        }

        final Episode targetEpisode = inProgressEp;
        binding.homeResumeSection.setVisibility(View.VISIBLE);
        binding.homeResumeEpisodeTitle.setText(targetEpisode.title);
        binding.homeResumeCategory.setText(targetEpisode.category);
        int remaining = Math.max(0, targetEpisode.duration - inProgressSeconds);
        binding.homeResumeRemaining.setText(" • Restent " + FormatUtils.formatSeconds(remaining));

        int progressPermille = targetEpisode.duration > 0
                ? Math.max(0, Math.min(1000, Math.round((inProgressSeconds * 1000f) / targetEpisode.duration)))
                : 0;
        binding.homeResumeProgressBar.setProgress(progressPermille);

        int coverRes = FormatUtils.resolveDrawableId(requireContext(), targetEpisode.cover_path);
        if (coverRes != 0) {
            Glide.with(this)
                    .load(coverRes)
                    .centerCrop()
                    .into(binding.homeResumeCover);
        }

        View.OnClickListener resumeListener = v -> discoverViewModel.playEpisode(targetEpisode, true);
        binding.homeResumeActionLabel.setOnClickListener(resumeListener);
        binding.homeResumeCard.setOnClickListener(resumeListener);
        binding.homeResumePlayButton.setOnClickListener(resumeListener);
    }

    @NonNull
    private List<RecommendedEpisodeItem> resolveRankedRecommendations() {
        RecommendationUiState state = discoverViewModel.getRecommendationState().getValue();
        if (state instanceof RecommendationUiState.Success) {
            return ((RecommendationUiState.Success) state).items;
        } else if (state instanceof RecommendationUiState.Error) {
            return ((RecommendationUiState.Error) state).fallbackItems;
        }
        List<Episode> allEpisodes = discoverViewModel.getAllEpisodes().getValue();
        if (allEpisodes == null || allEpisodes.isEmpty()) {
            return Collections.emptyList();
        }
        List<RecommendedEpisodeItem> loadingList = new ArrayList<>(allEpisodes.size());
        for (Episode ep : allEpisodes) {
            loadingList.add(new RecommendedEpisodeItem(
                    ep,
                    "Analyse de votre profil et historique en cours...",
                    false
            ));
        }
        return loadingList;
    }

    private void renderFeaturedRecommendation() {
        if (binding == null) {
            return;
        }
        String query = discoverViewModel.getSearchQuery().getValue();
        String category = discoverViewModel.getSelectedCategory().getValue();
        boolean showHomeOverview = (query == null || query.isEmpty())
                && ("Toutes".equals(category) || category == null);

        List<RecommendedEpisodeItem> ranked = resolveRankedRecommendations();
        if (sheetAdapter != null) {
            sheetAdapter.submitList(ranked);
        }

        if (!showHomeOverview || ranked.isEmpty()) {
            binding.homeRecommendedSection.setVisibility(View.GONE);
            return;
        }

        binding.homeRecommendedSection.setVisibility(View.VISIBLE);
        RecommendationUiState recState = discoverViewModel.getRecommendationState().getValue();

        if (recState instanceof RecommendationUiState.Loading) {
            binding.homeRecsLoadingSpinner.setVisibility(View.VISIBLE);
            binding.homeRecsRefreshButton.setVisibility(View.GONE);
            binding.homeRecsHeadlineRow.setVisibility(View.VISIBLE);
            binding.homeRecsSparkleIcon.setVisibility(View.GONE);
            binding.homeRecsHeadlineText.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.discover_text_secondary)
            );
            binding.homeRecsHeadlineText.setText(
                    "Classement selon vos thèmes (" + formatTopTopicsPreview() + ")..."
            );
            binding.homeRecsErrorBanner.setVisibility(View.GONE);
        } else if (recState instanceof RecommendationUiState.Success) {
            binding.homeRecsLoadingSpinner.setVisibility(View.GONE);
            binding.homeRecsRefreshButton.setVisibility(View.VISIBLE);
            binding.homeRecsHeadlineRow.setVisibility(View.VISIBLE);
            binding.homeRecsSparkleIcon.setVisibility(View.VISIBLE);
            binding.homeRecsHeadlineText.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.discover_lavender_light)
            );
            binding.homeRecsHeadlineText.setText(((RecommendationUiState.Success) recState).headline);
            binding.homeRecsErrorBanner.setVisibility(View.GONE);
        } else if (recState instanceof RecommendationUiState.Error) {
            binding.homeRecsLoadingSpinner.setVisibility(View.GONE);
            binding.homeRecsRefreshButton.setVisibility(View.VISIBLE);
            binding.homeRecsHeadlineRow.setVisibility(View.GONE);
            binding.homeRecsErrorBanner.setVisibility(View.VISIBLE);
            binding.homeRecsErrorMessage.setText(((RecommendationUiState.Error) recState).message);
        }

        RecommendedEpisodeItem featured = ranked.get(0);
        Episode ep = featured.episode;

        int coverRes = FormatUtils.resolveDrawableId(requireContext(), ep.cover_path);
        if (coverRes != 0) {
            Glide.with(this)
                    .load(coverRes)
                    .centerCrop()
                    .into(binding.homeFeaturedCover);
        }
        binding.homeFeaturedDurationBadge.setText(FormatUtils.formatSeconds(ep.duration));
        binding.homeFeaturedTitle.setText(ep.title);
        binding.homeFeaturedReason.setText(featured.reason);
        binding.homeFeaturedCategoryTag.setText(ep.category);
        binding.homeFeaturedLevelTag.setText(ep.level);

        binding.homeFeaturedCard.setOnClickListener(v -> discoverViewModel.navigateToDetail(ep.id));
        binding.homeFeaturedPlayButton.setOnClickListener(v -> discoverViewModel.playEpisode(ep, true));
        binding.homeFeaturedFavoriteButton.setOnClickListener(v -> discoverViewModel.toggleFavorite(ep.id));

        Set<Long> favIds = discoverViewModel.getFavoriteEpisodeIds().getValue();
        renderFeaturedFavoriteButton(favIds != null ? favIds : Collections.emptySet());
    }

    private void renderFeaturedFavoriteButton(@NonNull Set<Long> favoriteIds) {
        if (binding == null) {
            return;
        }
        List<RecommendedEpisodeItem> ranked = resolveRankedRecommendations();
        if (ranked.isEmpty()) {
            return;
        }
        long featuredId = ranked.get(0).episode.id;
        boolean isFav = favoriteIds.contains(featuredId);
        binding.homeFeaturedFavoriteButton.setImageResource(
                isFav ? R.drawable.ic_nav_bookmark : R.drawable.ic_bookmark_border
        );
        int tint = ContextCompat.getColor(
                requireContext(),
                isFav ? R.color.discover_lavender : R.color.discover_text_muted
        );
        ImageViewCompat.setImageTintList(
                binding.homeFeaturedFavoriteButton,
                ColorStateList.valueOf(tint)
        );
        binding.homeFeaturedFavoriteButton.setContentDescription(
                isFav ? "Retirer des favoris" : "Ajouter aux favoris"
        );
    }

    private void renderFilteredHeaderAndEmpty(int count) {
        if (binding == null) {
            return;
        }
        String query = discoverViewModel.getSearchQuery().getValue();
        String category = discoverViewModel.getSelectedCategory().getValue();

        if (query != null && !query.isEmpty()) {
            binding.homeListSectionTitle.setText("Résultats (" + count + ")");
        } else if (category != null && !"Toutes".equals(category)) {
            binding.homeListSectionTitle.setText(category + " (" + count + ")");
        } else {
            binding.homeListSectionTitle.setText(R.string.home_popular_categories);
        }

        if (count == 0) {
            binding.homeEpisodesRecycler.setVisibility(View.GONE);
            binding.homeEmptyContainer.setVisibility(View.VISIBLE);
        } else {
            binding.homeEpisodesRecycler.setVisibility(View.VISIBLE);
            binding.homeEmptyContainer.setVisibility(View.GONE);
        }
    }

    @NonNull
    private String formatTopTopicsPreview() {
        Set<String> topics = discoverViewModel.getPreferredTopics().getValue();
        if (topics == null || topics.isEmpty()) {
            topics = UserPreferencesRepository.DEFAULT_TOPICS;
        }
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (String topic : topics) {
            if (count >= 3) {
                break;
            }
            if (count > 0) {
                sb.append(", ");
            }
            sb.append(topic);
            count++;
        }
        return sb.toString();
    }

    @NonNull
    private String formatAllTopics() {
        Set<String> topics = discoverViewModel.getPreferredTopics().getValue();
        if (topics == null || topics.isEmpty()) {
            topics = UserPreferencesRepository.DEFAULT_TOPICS;
        }
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (String topic : topics) {
            if (!first) {
                sb.append(", ");
            }
            sb.append(topic);
            first = false;
        }
        return sb.toString();
    }

    private void updateSheetSubtitle() {
        if (sheetBinding != null) {
            sheetBinding.sheetRecsTopicsSubtitle.setText(
                    "Basé sur vos préférences : " + formatAllTopics()
            );
        }
    }

    private void showRecommendationsBottomSheet() {
        if (recommendationsSheetDialog != null && recommendationsSheetDialog.isShowing()) {
            return;
        }
        sheetBinding = BottomSheetRecommendationsBinding.inflate(getLayoutInflater());
        recommendationsSheetDialog = new BottomSheetDialog(requireContext());
        recommendationsSheetDialog.setContentView(sheetBinding.getRoot());

        sheetAdapter = new RecommendationAdapter(episode -> {
            if (recommendationsSheetDialog != null) {
                recommendationsSheetDialog.dismiss();
            }
            discoverViewModel.navigateToDetail(episode.id);
        });
        sheetBinding.sheetRecommendationsRecycler.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );
        sheetBinding.sheetRecommendationsRecycler.setAdapter(sheetAdapter);
        sheetAdapter.submitList(resolveRankedRecommendations());
        updateSheetSubtitle();

        sheetBinding.sheetRefreshRecsButton.setOnClickListener(
                v -> discoverViewModel.refreshRecommendations()
        );

        recommendationsSheetDialog.setOnDismissListener(d -> {
            recommendationsSheetDialog = null;
            sheetBinding = null;
            sheetAdapter = null;
        });
        recommendationsSheetDialog.show();
    }

    private void showAboutDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_about, null);
        new MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Discover_MaterialAlertDialog)
                .setTitle(R.string.app_name)
                .setView(dialogView)
                .setPositiveButton(R.string.action_close, null)
                .show();
    }
}
