package com.example.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.example.data.model.Episode;
import com.example.databinding.ItemEpisodeCardBinding;
import com.example.databinding.ItemSectionHeaderBinding;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Adaptateur mixte (en-têtes de section + cartes d'épisodes) pour l'écran Ma bibliothèque,
 * distinguant les favoris, les lectures en cours et l'historique récent.
 */
public class CollectionListAdapter extends ListAdapter<CollectionListAdapter.CollectionItem, RecyclerView.ViewHolder> {

    private static final int VIEW_TYPE_HEADER = 0;
    private static final int VIEW_TYPE_EPISODE = 1;
    private static final String PAYLOAD_FAVORITE = "payload_favorite";

    /**
     * Écouteur d'action sur un épisode de la bibliothèque.
     */
    public interface OnCollectionEpisodeListener {
        void onEpisodeClick(@NonNull Episode episode, boolean resumePlayback);

        void onToggleFavorite(@NonNull Episode episode);
    }

    /**
     * Modèle scellé des éléments affichables dans le RecyclerView de Ma bibliothèque.
     */
    public interface CollectionItem {
        @NonNull
        String getStableKey();
    }

    /**
     * Élément d'en-tête de section (ex. « En cours d'écoute » ou « Écoutés récemment »).
     */
    public static final class HeaderItem implements CollectionItem {
        @NonNull
        public final String key;
        @NonNull
        public final String title;
        public final boolean topSpacing;

        public HeaderItem(@NonNull String key, @NonNull String title, boolean topSpacing) {
            this.key = key;
            this.title = title;
            this.topSpacing = topSpacing;
        }

        @NonNull
        @Override
        public String getStableKey() {
            return key;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof HeaderItem)) return false;
            HeaderItem that = (HeaderItem) o;
            return topSpacing == that.topSpacing
                    && key.equals(that.key)
                    && title.equals(that.title);
        }

        @Override
        public int hashCode() {
            return Objects.hash(key, title, topSpacing);
        }
    }

    /**
     * Élément d'épisode avec indicateur de comportement au clic (reprise ou fiche détail).
     */
    public static final class EpisodeItem implements CollectionItem {
        @NonNull
        public final String key;
        @NonNull
        public final Episode episode;
        public final boolean resumeOnClick;

        public EpisodeItem(@NonNull String key, @NonNull Episode episode, boolean resumeOnClick) {
            this.key = key;
            this.episode = episode;
            this.resumeOnClick = resumeOnClick;
        }

        @NonNull
        @Override
        public String getStableKey() {
            return key;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof EpisodeItem)) return false;
            EpisodeItem that = (EpisodeItem) o;
            return resumeOnClick == that.resumeOnClick
                    && key.equals(that.key)
                    && episode.equals(that.episode);
        }

        @Override
        public int hashCode() {
            return Objects.hash(key, episode, resumeOnClick);
        }
    }

    private static final DiffUtil.ItemCallback<CollectionItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<CollectionItem>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull CollectionItem oldItem,
                        @NonNull CollectionItem newItem
                ) {
                    return oldItem.getStableKey().equals(newItem.getStableKey());
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull CollectionItem oldItem,
                        @NonNull CollectionItem newItem
                ) {
                    return oldItem.equals(newItem);
                }
            };

    @NonNull
    private final OnCollectionEpisodeListener listener;
    private final Set<Long> favoriteIds = new HashSet<>();

    public CollectionListAdapter(@NonNull OnCollectionEpisodeListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    /**
     * Met à jour les favoris courants sans recharger les vignettes déjà liées.
     */
    public void setFavoriteIds(@NonNull Set<Long> updatedFavorites) {
        if (favoriteIds.equals(updatedFavorites)) {
            return;
        }
        favoriteIds.clear();
        favoriteIds.addAll(updatedFavorites);
        notifyItemRangeChanged(0, getItemCount(), PAYLOAD_FAVORITE);
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position) instanceof HeaderItem ? VIEW_TYPE_HEADER : VIEW_TYPE_EPISODE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_HEADER) {
            ItemSectionHeaderBinding binding = ItemSectionHeaderBinding.inflate(inflater, parent, false);
            return new HeaderViewHolder(binding);
        } else {
            ItemEpisodeCardBinding binding = ItemEpisodeCardBinding.inflate(inflater, parent, false);
            return new EpisodeAdapter.EpisodeViewHolder(binding);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        CollectionItem item = getItem(position);
        if (holder instanceof HeaderViewHolder && item instanceof HeaderItem) {
            ((HeaderViewHolder) holder).bind((HeaderItem) item);
        } else if (holder instanceof EpisodeAdapter.EpisodeViewHolder && item instanceof EpisodeItem) {
            EpisodeItem epItem = (EpisodeItem) item;
            boolean isFavorite = favoriteIds.contains(epItem.episode.id);
            ((EpisodeAdapter.EpisodeViewHolder) holder).bind(
                    epItem.episode,
                    isFavorite,
                    new EpisodeAdapter.OnEpisodeActionListener() {
                        @Override
                        public void onEpisodeClick(@NonNull Episode episode) {
                            listener.onEpisodeClick(episode, epItem.resumeOnClick);
                        }

                        @Override
                        public void onToggleFavorite(@NonNull Episode episode) {
                            listener.onToggleFavorite(episode);
                        }
                    }
            );
        }
    }

    @Override
    public void onBindViewHolder(
            @NonNull RecyclerView.ViewHolder holder,
            int position,
            @NonNull List<Object> payloads
    ) {
        if (payloads.contains(PAYLOAD_FAVORITE)
                && holder instanceof EpisodeAdapter.EpisodeViewHolder) {
            CollectionItem item = getItem(position);
            if (item instanceof EpisodeItem) {
                ((EpisodeAdapter.EpisodeViewHolder) holder)
                        .bindFavoriteState(favoriteIds.contains(((EpisodeItem) item).episode.id));
            }
        } else {
            super.onBindViewHolder(holder, position, payloads);
        }
    }

    static class HeaderViewHolder extends RecyclerView.ViewHolder {

        private final ItemSectionHeaderBinding binding;

        HeaderViewHolder(@NonNull ItemSectionHeaderBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull HeaderItem item) {
            Context context = binding.getRoot().getContext();
            int topPx = item.topSpacing
                    ? Math.round(12f * context.getResources().getDisplayMetrics().density)
                    : 0;
            int verticalPad = Math.round(8f * context.getResources().getDisplayMetrics().density);
            binding.getRoot().setPadding(0, verticalPad + topPx, 0, verticalPad);
            binding.sectionHeaderTitle.setText(item.title);
            binding.sectionHeaderAction.setVisibility(View.GONE);
        }
    }
}
