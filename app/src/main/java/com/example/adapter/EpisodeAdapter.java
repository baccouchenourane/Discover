package com.example.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.R;
import com.example.data.model.Episode;
import com.example.databinding.ItemEpisodeCardBinding;
import com.example.utils.FormatUtils;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Adaptateur RecyclerView avec DiffUtil affichant les cartes d'épisodes DISCOVER
 * avec vignette, durée, catégorie, niveau et bouton de mise en favori.
 */
public class EpisodeAdapter extends ListAdapter<Episode, EpisodeAdapter.EpisodeViewHolder> {

    private static final String PAYLOAD_FAVORITE = "payload_favorite";

    /**
     * Écouteur des interactions sur une carte d'épisode.
     */
    public interface OnEpisodeActionListener {
        void onEpisodeClick(@NonNull Episode episode);

        void onToggleFavorite(@NonNull Episode episode);
    }

    private static final DiffUtil.ItemCallback<Episode> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<Episode>() {
                @Override
                public boolean areItemsTheSame(@NonNull Episode oldItem, @NonNull Episode newItem) {
                    return oldItem.id == newItem.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull Episode oldItem, @NonNull Episode newItem) {
                    return oldItem.equals(newItem);
                }
            };

    @NonNull
    private final OnEpisodeActionListener listener;
    private final Set<Long> favoriteIds = new HashSet<>();

    public EpisodeAdapter(@NonNull OnEpisodeActionListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
        setHasStableIds(true);
    }

    /**
     * Met à jour l'ensemble des identifiants favoris et rafraîchit uniquement l'icône des cartes.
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
    public long getItemId(int position) {
        return getItem(position).id;
    }

    @NonNull
    @Override
    public EpisodeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemEpisodeCardBinding binding = ItemEpisodeCardBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new EpisodeViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull EpisodeViewHolder holder, int position) {
        Episode episode = getItem(position);
        boolean isFavorite = favoriteIds.contains(episode.id);
        holder.bind(episode, isFavorite, listener);
    }

    @Override
    public void onBindViewHolder(
            @NonNull EpisodeViewHolder holder,
            int position,
            @NonNull List<Object> payloads
    ) {
        if (payloads.contains(PAYLOAD_FAVORITE)) {
            Episode episode = getItem(position);
            holder.bindFavoriteState(favoriteIds.contains(episode.id));
        } else {
            super.onBindViewHolder(holder, position, payloads);
        }
    }

    /**
     * ViewHolder réutilisable pour le layout {@link ItemEpisodeCardBinding}.
     */
    public static class EpisodeViewHolder extends RecyclerView.ViewHolder {

        private final ItemEpisodeCardBinding binding;

        public EpisodeViewHolder(@NonNull ItemEpisodeCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(
                @NonNull Episode episode,
                boolean isFavorite,
                @NonNull OnEpisodeActionListener listener
        ) {
            Context context = binding.getRoot().getContext();
            RecyclerView.LayoutParams params =
                    (RecyclerView.LayoutParams) binding.episodeCardRoot.getLayoutParams();
            if (params != null) {
                int spacingPx = Math.round(10f * context.getResources().getDisplayMetrics().density);
                params.bottomMargin = spacingPx;
                binding.episodeCardRoot.setLayoutParams(params);
            }

            binding.episodeTitleText.setText(episode.title);
            binding.episodeDescriptionText.setText(episode.description);
            binding.episodeDurationText.setText(FormatUtils.formatDurationMinutes(episode.duration));
            binding.episodeCategoryText.setText(episode.category);
            binding.episodeLevelText.setText(episode.level);
            binding.episodeCategoryRocket.setVisibility(
                    "NASA".equalsIgnoreCase(episode.category) ? View.VISIBLE : View.GONE
            );

            int coverRes = FormatUtils.resolveDrawableId(context, episode.cover_path);
            if (coverRes != 0) {
                Glide.with(context)
                        .load(coverRes)
                        .centerCrop()
                        .into(binding.episodeCoverImage);
            } else {
                binding.episodeCoverImage.setImageResource(0);
            }
            binding.episodeCoverImage.setContentDescription(episode.title);

            bindFavoriteState(isFavorite);

            binding.episodeCardRoot.setOnClickListener(v -> listener.onEpisodeClick(episode));
            binding.episodeFavoriteButton.setOnClickListener(v -> listener.onToggleFavorite(episode));
        }

        public void bindFavoriteState(boolean isFavorite) {
            Context context = binding.getRoot().getContext();
            binding.episodeFavoriteButton.setImageResource(
                    isFavorite ? R.drawable.ic_nav_bookmark : R.drawable.ic_bookmark_border
            );
            int tint = ContextCompat.getColor(
                    context,
                    isFavorite ? R.color.discover_lavender : R.color.discover_text_muted
            );
            ImageViewCompat.setImageTintList(
                    binding.episodeFavoriteButton,
                    ColorStateList.valueOf(tint)
            );
            binding.episodeFavoriteButton.setContentDescription(
                    isFavorite ? "Retirer des favoris" : "Ajouter aux favoris"
            );
        }
    }
}
