package com.example.ui.explore;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;
import com.example.adapter.CategoryChipAdapter;
import com.example.adapter.GalleryMosaicAdapter;
import com.example.data.model.VisualResource;
import com.example.databinding.FragmentGalleryBinding;
import com.example.ui.DiscoverViewModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Galerie visuelle en mosaïque à deux colonnes permettant d'explorer et d'inspecter
 * indépendamment les ressources documentaires d'un épisode.
 */
public class GalleryFragment extends Fragment {

    private static final String ARG_EPISODE_ID = "arg_episode_id";
    private static final String ARG_INITIAL_VISUAL_ID = "arg_initial_visual_id";
    private static final List<String> FILTER_OPTIONS =
            Collections.unmodifiableList(Arrays.asList("Tous", "Illustration", "Document", "Image"));

    @Nullable
    private FragmentGalleryBinding binding;
    private DiscoverViewModel discoverViewModel;
    private CategoryChipAdapter filterAdapter;
    private GalleryMosaicAdapter mosaicAdapter;

    private long episodeId = -1L;
    @Nullable
    private Long initialVisualId = null;
    private boolean hasHandledInitialVisual = false;
    @NonNull
    private String selectedTypeFilter = "Tous";
    @NonNull
    private List<VisualResource> allVisuals = Collections.emptyList();

    /**
     * Crée une instance de la galerie pour l'épisode {@code episodeId}.
     */
    @NonNull
    public static GalleryFragment newInstance(long episodeId, @Nullable Long initialVisualId) {
        GalleryFragment fragment = new GalleryFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_EPISODE_ID, episodeId);
        if (initialVisualId != null) {
            args.putLong(ARG_INITIAL_VISUAL_ID, initialVisualId);
        }
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            episodeId = getArguments().getLong(ARG_EPISODE_ID, -1L);
            if (getArguments().containsKey(ARG_INITIAL_VISUAL_ID)) {
                initialVisualId = getArguments().getLong(ARG_INITIAL_VISUAL_ID);
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentGalleryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        discoverViewModel = new ViewModelProvider(requireActivity()).get(DiscoverViewModel.class);

        setupRecyclerViews();
        setupListeners();
        observeEpisodeData();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void setupRecyclerViews() {
        if (binding == null) {
            return;
        }
        filterAdapter = new CategoryChipAdapter(FILTER_OPTIONS, selectedTypeFilter, category -> {
            selectedTypeFilter = category;
            filterAdapter.setSelectedCategory(category);
            applyFilter();
        });
        binding.galleryFilterRecycler.setLayoutManager(
                new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
        );
        binding.galleryFilterRecycler.setAdapter(filterAdapter);

        mosaicAdapter = new GalleryMosaicAdapter(new GalleryMosaicAdapter.OnGalleryActionListener() {
            @Override
            public void onInspectVisual(@NonNull VisualResource visual) {
                discoverViewModel.inspectVisual(visual);
            }

            @Override
            public void onJumpToVisual(@NonNull VisualResource visual) {
                discoverViewModel.jumpToVisualTimestamp(visual);
            }
        });
        StaggeredGridLayoutManager gridManager =
                new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL);
        gridManager.setGapStrategy(StaggeredGridLayoutManager.GAP_HANDLING_MOVE_ITEMS_BETWEEN_SPANS);
        binding.galleryMosaicRecycler.setLayoutManager(gridManager);
        binding.galleryMosaicRecycler.setAdapter(mosaicAdapter);
    }

    private void setupListeners() {
        if (binding == null) {
            return;
        }
        binding.galleryBackButton.setOnClickListener(v -> discoverViewModel.navigateBack());
    }

    private void observeEpisodeData() {
        discoverViewModel.getEpisodeWithVisuals(episodeId).observe(getViewLifecycleOwner(), data -> {
            if (data == null || binding == null) {
                return;
            }
            binding.galleryEpisodeTitleText.setText(data.episode.title);
            allVisuals = data.getSortedVisuals();
            applyFilter();

            if (!hasHandledInitialVisual && initialVisualId != null) {
                hasHandledInitialVisual = true;
                for (VisualResource vis : allVisuals) {
                    if (vis.id == initialVisualId) {
                        discoverViewModel.inspectVisual(vis);
                        break;
                    }
                }
            }
        });
    }

    private void applyFilter() {
        if (binding == null) {
            return;
        }
        List<VisualResource> filtered;
        if ("Tous".equals(selectedTypeFilter)) {
            filtered = allVisuals;
        } else {
            List<VisualResource> subset = new ArrayList<>();
            for (VisualResource vis : allVisuals) {
                if (vis.type.equalsIgnoreCase(selectedTypeFilter)) {
                    subset.add(vis);
                }
            }
            filtered = subset;
        }

        binding.galleryCountBadge.setText(filtered.size() + " res.");
        mosaicAdapter.submitList(filtered);

        boolean empty = filtered.isEmpty();
        binding.galleryEmptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.galleryMosaicRecycler.setVisibility(empty ? View.GONE : View.VISIBLE);
    }
}
