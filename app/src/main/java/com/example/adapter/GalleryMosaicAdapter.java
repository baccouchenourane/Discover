package com.example.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.data.model.VisualResource;
import com.example.databinding.ItemGalleryMosaicBinding;
import com.example.utils.FormatUtils;

/**
 * Adaptateur de la grille mosaïque (2 colonnes décalées) dans la galerie exploratoire.
 */
public class GalleryMosaicAdapter extends ListAdapter<VisualResource, GalleryMosaicAdapter.MosaicViewHolder> {

    /**
     * Rappels d'interaction sur une carte de la galerie.
     */
    public interface OnGalleryActionListener {
        void onInspectVisual(@NonNull VisualResource visual);

        void onJumpToVisual(@NonNull VisualResource visual);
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

    private final OnGalleryActionListener listener;

    public GalleryMosaicAdapter(@NonNull OnGalleryActionListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public MosaicViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemGalleryMosaicBinding binding = ItemGalleryMosaicBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new MosaicViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull MosaicViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static final class MosaicViewHolder extends RecyclerView.ViewHolder {

        private final ItemGalleryMosaicBinding binding;

        MosaicViewHolder(@NonNull ItemGalleryMosaicBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull VisualResource visual, @NonNull OnGalleryActionListener listener) {
            // Proportions variées pour reproduire la grille mosaïque décalée
            ConstraintLayout.LayoutParams params =
                    (ConstraintLayout.LayoutParams) binding.galleryItemImage.getLayoutParams();
            long mod = visual.id % 3L;
            if (mod == 0L) {
                params.dimensionRatio = "1:1";
            } else if (mod == 1L) {
                params.dimensionRatio = "4:3";
            } else {
                params.dimensionRatio = "16:10";
            }
            binding.galleryItemImage.setLayoutParams(params);

            int resId = FormatUtils.resolveDrawableId(binding.getRoot().getContext(), visual.file_path);
            if (resId != 0) {
                Glide.with(binding.galleryItemImage)
                        .load(resId)
                        .centerCrop()
                        .into(binding.galleryItemImage);
            }
            binding.galleryItemImage.setContentDescription(visual.title);
            binding.galleryItemTimestamp.setText(FormatUtils.formatSeconds(visual.timestamp));
            binding.galleryItemTitle.setText(visual.title);
            binding.galleryItemDescription.setText(visual.description);
            binding.galleryItemSource.setText(visual.source);

            binding.galleryCardRoot.setOnClickListener(v -> listener.onInspectVisual(visual));
            binding.galleryItemJumpButton.setOnClickListener(v -> listener.onJumpToVisual(visual));
        }
    }
}
