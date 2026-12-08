package com.example.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.example.R;
import com.example.data.model.Episode;
import com.example.databinding.ItemRecommendationRowBinding;
import com.example.ui.RecommendedEpisodeItem;

/**
 * Adaptateur affichant le classement complet des épisodes recommandés dans la feuille « Voir tout ».
 */
public class RecommendationAdapter
        extends ListAdapter<RecommendedEpisodeItem, RecommendationAdapter.RecommendationViewHolder> {

    /**
     * Écouteur de sélection d'un épisode recommandé.
     */
    public interface OnRecommendationClickListener {
        void onRecommendationClick(@NonNull Episode episode);
    }

    private static final DiffUtil.ItemCallback<RecommendedEpisodeItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<RecommendedEpisodeItem>() {
                @Override
                public boolean areItemsTheSame(
                        @NonNull RecommendedEpisodeItem oldItem,
                        @NonNull RecommendedEpisodeItem newItem
                ) {
                    return oldItem.episode.id == newItem.episode.id;
                }

                @Override
                public boolean areContentsTheSame(
                        @NonNull RecommendedEpisodeItem oldItem,
                        @NonNull RecommendedEpisodeItem newItem
                ) {
                    return oldItem.episode.equals(newItem.episode)
                            && oldItem.reason.equals(newItem.reason)
                            && oldItem.isAiGenerated == newItem.isAiGenerated;
                }
            };

    @NonNull
    private final OnRecommendationClickListener listener;

    public RecommendationAdapter(@NonNull OnRecommendationClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public RecommendationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRecommendationRowBinding binding = ItemRecommendationRowBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new RecommendationViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull RecommendationViewHolder holder, int position) {
        holder.bind(getItem(position), position, listener);
    }

    static class RecommendationViewHolder extends RecyclerView.ViewHolder {

        private final ItemRecommendationRowBinding binding;

        RecommendationViewHolder(@NonNull ItemRecommendationRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(
                @NonNull RecommendedEpisodeItem item,
                int position,
                @NonNull OnRecommendationClickListener listener
        ) {
            Context context = binding.getRoot().getContext();
            boolean isTopPick = position == 0;

            binding.recommendationRankBadge.setText("#" + (position + 1));
            binding.recommendationRankBadge.setBackgroundResource(
                    isTopPick ? R.drawable.bg_circle_lavender : R.drawable.bg_circle_surface_border
            );
            binding.recommendationRankBadge.setTextColor(
                    ContextCompat.getColor(
                            context,
                            isTopPick ? R.color.discover_background : R.color.discover_lavender_light
                    )
            );
            binding.recommendationRowRoot.setBackgroundResource(
                    isTopPick ? R.drawable.bg_resume_card : R.drawable.bg_item_container_12
            );

            binding.recommendationEpisodeTitle.setText(item.episode.title);
            binding.recommendationReasonText.setText(item.reason);
            binding.recommendationRowRoot.setOnClickListener(
                    v -> listener.onRecommendationClick(item.episode)
            );
        }
    }
}
