package com.example.ui.library;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.R;
import com.example.adapter.CollectionListAdapter;
import com.example.data.model.Episode;
import com.example.databinding.FragmentCollectionBinding;
import com.example.ui.DiscoverViewModel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fragment de l'écran Ma bibliothèque regroupant les onglets « Favoris » et « Historique »
 * avec les épisodes en cours de lecture et l'historique récent persistés dans Room.
 */
public class CollectionFragment extends Fragment {

    private FragmentCollectionBinding binding;
    private DiscoverViewModel discoverViewModel;
    private CollectionListAdapter listAdapter;

    private int selectedTabIndex = 0;

    public static CollectionFragment newInstance() {
        return new CollectionFragment();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentCollectionBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        discoverViewModel = new ViewModelProvider(requireActivity()).get(DiscoverViewModel.class);

        setupTabSwitcher();
        setupRecycler();
        observeViewModel();
        renderCollectionUi();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void setupTabSwitcher() {
        binding.collectionFavoritesTab.setOnClickListener(v -> {
            if (selectedTabIndex != 0) {
                selectedTabIndex = 0;
                renderCollectionUi();
            }
        });
        binding.collectionHistoryTab.setOnClickListener(v -> {
            if (selectedTabIndex != 1) {
                selectedTabIndex = 1;
                renderCollectionUi();
            }
        });
    }

    private void setupRecycler() {
        listAdapter = new CollectionListAdapter(new CollectionListAdapter.OnCollectionEpisodeListener() {
            @Override
            public void onEpisodeClick(@NonNull Episode episode, boolean resumePlayback) {
                if (resumePlayback) {
                    discoverViewModel.playEpisode(episode, true);
                } else {
                    discoverViewModel.navigateToDetail(episode.id);
                }
            }

            @Override
            public void onToggleFavorite(@NonNull Episode episode) {
                discoverViewModel.toggleFavorite(episode.id);
            }
        });
        binding.collectionRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.collectionRecycler.setAdapter(listAdapter);
    }

    private void observeViewModel() {
        discoverViewModel.getFavoriteEpisodes().observe(getViewLifecycleOwner(), unused -> renderCollectionUi());
        discoverViewModel.getAllEpisodes().observe(getViewLifecycleOwner(), unused -> renderCollectionUi());
        discoverViewModel.getProgressMap().observe(getViewLifecycleOwner(), unused -> renderCollectionUi());
        discoverViewModel.getRecentListeningEpisodes().observe(getViewLifecycleOwner(), unused -> renderCollectionUi());
        discoverViewModel.getFavoriteEpisodeIds().observe(getViewLifecycleOwner(), favIds ->
                listAdapter.setFavoriteIds(favIds != null ? favIds : Collections.emptySet())
        );
    }

    private void renderCollectionUi() {
        if (binding == null) {
            return;
        }

        List<Episode> favoriteEpisodes = nonNull(discoverViewModel.getFavoriteEpisodes().getValue());
        List<Episode> allEpisodes = nonNull(discoverViewModel.getAllEpisodes().getValue());
        List<Episode> recentEpisodes = nonNull(discoverViewModel.getRecentListeningEpisodes().getValue());
        Map<Long, Integer> progressMap = discoverViewModel.getProgressMap().getValue();
        if (progressMap == null) {
            progressMap = Collections.emptyMap();
        }

        List<Episode> inProgressEpisodes = new ArrayList<>();
        Set<Long> inProgressIds = new HashSet<>();
        for (Episode ep : allEpisodes) {
            Integer pos = progressMap.get(ep.id);
            if (pos != null && pos > 0) {
                inProgressEpisodes.add(ep);
                inProgressIds.add(ep.id);
            }
        }

        List<Episode> historyOnlyEpisodes = new ArrayList<>();
        for (Episode ep : recentEpisodes) {
            if (!inProgressIds.contains(ep.id)) {
                historyOnlyEpisodes.add(ep);
            }
        }

        Set<Long> distinctHistoryIds = new LinkedHashSet<>(inProgressIds);
        for (Episode ep : recentEpisodes) {
            distinctHistoryIds.add(ep.id);
        }
        int historyTabCount = distinctHistoryIds.size();

        binding.collectionFavoritesTab.setText("Favoris (" + favoriteEpisodes.size() + ")");
        binding.collectionHistoryTab.setText("Historique (" + historyTabCount + ")");

        boolean isFavoritesTab = selectedTabIndex == 0;
        stylePillTab(binding.collectionFavoritesTab, isFavoritesTab);
        stylePillTab(binding.collectionHistoryTab, !isFavoritesTab);

        if (isFavoritesTab) {
            binding.collectionEmptyHistory.setVisibility(View.GONE);
            if (favoriteEpisodes.isEmpty()) {
                binding.collectionRecycler.setVisibility(View.GONE);
                binding.collectionEmptyFavorites.setVisibility(View.VISIBLE);
                listAdapter.submitList(Collections.emptyList());
            } else {
                binding.collectionEmptyFavorites.setVisibility(View.GONE);
                binding.collectionRecycler.setVisibility(View.VISIBLE);
                List<CollectionListAdapter.CollectionItem> items = new ArrayList<>(favoriteEpisodes.size());
                for (Episode ep : favoriteEpisodes) {
                    items.add(new CollectionListAdapter.EpisodeItem("fav_" + ep.id, ep, false));
                }
                listAdapter.submitList(items);
            }
        } else {
            binding.collectionEmptyFavorites.setVisibility(View.GONE);
            if (inProgressEpisodes.isEmpty() && recentEpisodes.isEmpty()) {
                binding.collectionRecycler.setVisibility(View.GONE);
                binding.collectionEmptyHistory.setVisibility(View.VISIBLE);
                listAdapter.submitList(Collections.emptyList());
            } else {
                binding.collectionEmptyHistory.setVisibility(View.GONE);
                binding.collectionRecycler.setVisibility(View.VISIBLE);
                List<CollectionListAdapter.CollectionItem> items = new ArrayList<>();
                if (!inProgressEpisodes.isEmpty()) {
                    items.add(new CollectionListAdapter.HeaderItem(
                            "header_in_progress",
                            "En cours d'écoute",
                            false
                    ));
                    for (Episode ep : inProgressEpisodes) {
                        items.add(new CollectionListAdapter.EpisodeItem("progress_" + ep.id, ep, true));
                    }
                }
                if (!historyOnlyEpisodes.isEmpty()) {
                    items.add(new CollectionListAdapter.HeaderItem(
                            "header_recent_history",
                            "Écoutés récemment",
                            !inProgressEpisodes.isEmpty()
                    ));
                    for (Episode ep : historyOnlyEpisodes) {
                        items.add(new CollectionListAdapter.EpisodeItem("history_" + ep.id, ep, false));
                    }
                }
                listAdapter.submitList(items);
            }
        }
    }

    private void stylePillTab(@NonNull android.widget.TextView tabView, boolean isSelected) {
        if (isSelected) {
            tabView.setBackgroundResource(R.drawable.bg_pill_lavender);
            tabView.setTextColor(ContextCompat.getColor(requireContext(), R.color.discover_background));
            tabView.setTypeface(tabView.getTypeface(), Typeface.BOLD);
        } else {
            tabView.setBackgroundResource(android.R.color.transparent);
            tabView.setTextColor(ContextCompat.getColor(requireContext(), R.color.discover_text_secondary));
            tabView.setTypeface(tabView.getTypeface(), Typeface.NORMAL);
        }
    }

    @NonNull
    private static <T> List<T> nonNull(@Nullable List<T> list) {
        return list != null ? list : Collections.emptyList();
    }
}
