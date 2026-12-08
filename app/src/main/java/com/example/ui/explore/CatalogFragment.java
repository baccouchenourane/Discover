package com.example.ui.explore;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.adapter.CategoryChipAdapter;
import com.example.adapter.EpisodeAdapter;
import com.example.data.model.Episode;
import com.example.databinding.FragmentCatalogBinding;
import com.example.ui.DiscoverViewModel;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Fragment de l'écran Explorer permettant la recherche par mots-clés
 * et le filtrage indépendant du catalogue complet par catégorie.
 */
public class CatalogFragment extends Fragment {

    private static final List<String> CATALOG_CATEGORIES = Arrays.asList(
            "Toutes", "NASA", "Sciences", "Psychologie", "Philosophie", "Culture générale"
    );

    private FragmentCatalogBinding binding;
    private DiscoverViewModel discoverViewModel;
    private CategoryChipAdapter categoryAdapter;
    private EpisodeAdapter episodeAdapter;
    private boolean isSyncingSearchInput = false;

    public static CatalogFragment newInstance() {
        return new CatalogFragment();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentCatalogBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        discoverViewModel = new ViewModelProvider(requireActivity()).get(DiscoverViewModel.class);

        setupSearchInput();
        setupCategoryRecycler();
        setupEpisodesRecycler();
        observeViewModel();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void setupSearchInput() {
        binding.catalogSearchEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!isSyncingSearchInput) {
                    discoverViewModel.setCatalogSearchQuery(s != null ? s.toString() : "");
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void setupCategoryRecycler() {
        String currentCat = discoverViewModel.getCatalogSelectedCategory().getValue();
        categoryAdapter = new CategoryChipAdapter(
                CATALOG_CATEGORIES,
                currentCat != null ? currentCat : "Toutes",
                category -> discoverViewModel.setCatalogCategory(category)
        );
        binding.catalogCategoryRecycler.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        );
        binding.catalogCategoryRecycler.setAdapter(categoryAdapter);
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
        binding.catalogEpisodesRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.catalogEpisodesRecycler.setAdapter(episodeAdapter);
    }

    private void observeViewModel() {
        discoverViewModel.getCatalogSearchQuery().observe(getViewLifecycleOwner(), query -> {
            String safeQuery = query != null ? query : "";
            CharSequence current = binding.catalogSearchEditText.getText();
            String existing = current != null ? current.toString() : "";
            if (!existing.equals(safeQuery)) {
                isSyncingSearchInput = true;
                binding.catalogSearchEditText.setText(safeQuery);
                binding.catalogSearchEditText.setSelection(safeQuery.length());
                isSyncingSearchInput = false;
            }
        });

        discoverViewModel.getCatalogSelectedCategory().observe(getViewLifecycleOwner(), category -> {
            categoryAdapter.setSelectedCategory(category != null ? category : "Toutes");
        });

        discoverViewModel.getFavoriteEpisodeIds().observe(getViewLifecycleOwner(), favIds -> {
            Set<Long> safeFavs = favIds != null ? favIds : Collections.emptySet();
            episodeAdapter.setFavoriteIds(safeFavs);
        });

        discoverViewModel.getCatalogFilteredEpisodes().observe(getViewLifecycleOwner(), episodes -> {
            List<Episode> safeList = episodes != null ? episodes : Collections.emptyList();
            episodeAdapter.submitList(safeList);
            if (safeList.isEmpty()) {
                binding.catalogEpisodesRecycler.setVisibility(View.GONE);
                binding.catalogEmptyContainer.setVisibility(View.VISIBLE);
            } else {
                binding.catalogEpisodesRecycler.setVisibility(View.VISIBLE);
                binding.catalogEmptyContainer.setVisibility(View.GONE);
            }
        });
    }
}
