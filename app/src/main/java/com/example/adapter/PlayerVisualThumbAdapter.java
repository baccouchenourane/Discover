package com.example.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.R;
import com.example.data.model.VisualResource;
import com.example.databinding.ItemPlayerVisualThumbBinding;
import com.example.utils.FormatUtils;

/**
 * Adaptateur du carrousel horizontal des miniatures visuelles dans le lecteur.
 */
public class PlayerVisualThumbAdapter
        extends ListAdapter<VisualResource, PlayerVisualThumbAdapter.ThumbViewHolder> {

    /**
     * Rappel déclenché lors du toucher sur une miniature pour accéder au moment correspondant.
     */
    public interface OnThumbClickListener {
        void onThumbClicked(@NonNull VisualResource visual);
    }

    private static final DiffUtil.ItemCallback<VisualResource> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<VisualResource>() {
                @Override
                public boolean areItemsTheSame(@NonNull VisualResource oldItem, @NonNull VisualResource newItem) {
                    return oldItem.id == newItem.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull VisualResource oldItem, @NonNull VisualResource newItem) {
                    return oldItem.equals(newItem);
                }
            };

    private final OnThumbClickListener listener;
    @Nullable
    private Long activeVisualId;
    @ColorInt
    private int accentColor = 0;

    public PlayerVisualThumbAdapter(@NonNull OnThumbClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    /**
     * Met à jour le visuel actif et la couleur d'accentuation extraite par Palette.
     */
    public void setHighlightState(@Nullable Long activeVisualId, @ColorInt int accentColor) {
        this.activeVisualId = activeVisualId;
        this.accentColor = accentColor;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ThumbViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPlayerVisualThumbBinding binding = ItemPlayerVisualThumbBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ThumbViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ThumbViewHolder holder, int position) {
        holder.bind(getItem(position), activeVisualId, accentColor, listener);
    }

    static final class ThumbViewHolder extends RecyclerView.ViewHolder {

        private final ItemPlayerVisualThumbBinding binding;

        ThumbViewHolder(@NonNull ItemPlayerVisualThumbBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(
                @NonNull VisualResource visual,
                @Nullable Long activeVisualId,
                @ColorInt int accentColor,
                @NonNull OnThumbClickListener listener
        ) {
            int resId = FormatUtils.resolveDrawableId(binding.getRoot().getContext(), visual.file_path);
            if (resId != 0) {
                Glide.with(binding.playerThumbImage)
                        .load(resId)
                        .centerCrop()
                        .into(binding.playerThumbImage);
            }
            binding.playerThumbImage.setContentDescription(visual.title);

            boolean isActive = activeVisualId != null && activeVisualId == visual.id;
            float density = binding.getRoot().getResources().getDisplayMetrics().density;
            int defaultBorder = ContextCompat.getColor(binding.getRoot().getContext(), R.color.discover_border);
            int strokeColor = isActive && accentColor != 0 ? accentColor : defaultBorder;
            binding.playerThumbCard.setStrokeColor(strokeColor);
            binding.playerThumbCard.setStrokeWidth(Math.round((isActive ? 2f : 1f) * density));

            binding.playerThumbCard.setOnClickListener(v -> listener.onThumbClicked(visual));
        }
    }
}
