package com.example.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.data.model.VisualResource;
import com.example.databinding.ItemVisualTimelineBinding;
import com.example.utils.FormatUtils;
import java.util.Locale;

/**
 * Adaptateur affichant la chronologie des visuels synchronisés sur la fiche d'un épisode.
 */
public class VisualTimelineAdapter extends ListAdapter<VisualResource, VisualTimelineAdapter.TimelineViewHolder> {

    /**
     * Actions utilisateur sur un élément de la chronologie.
     */
    public interface OnTimelineClickListener {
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

    private final OnTimelineClickListener listener;

    public VisualTimelineAdapter(@NonNull OnTimelineClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public TimelineViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemVisualTimelineBinding binding = ItemVisualTimelineBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new TimelineViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull TimelineViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static final class TimelineViewHolder extends RecyclerView.ViewHolder {

        private final ItemVisualTimelineBinding binding;

        TimelineViewHolder(@NonNull ItemVisualTimelineBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull VisualResource visual, @NonNull OnTimelineClickListener listener) {
            int resId = FormatUtils.resolveDrawableId(binding.getRoot().getContext(), visual.file_path);
            if (resId != 0) {
                Glide.with(binding.timelineThumbImage)
                        .load(resId)
                        .centerCrop()
                        .into(binding.timelineThumbImage);
            }
            binding.timelineThumbImage.setContentDescription(visual.title);
            binding.timelineTimestampText.setText(FormatUtils.formatSeconds(visual.timestamp));
            binding.timelineTypeText.setText(capitalizeFirst(visual.type));
            binding.timelineTitleText.setText(visual.title);
            binding.timelineDescriptionText.setText(visual.description);

            binding.timelineItemCard.setOnClickListener(v -> listener.onInspectVisual(visual));
            binding.timelineJumpButton.setOnClickListener(v -> listener.onJumpToVisual(visual));
        }

        @NonNull
        private static String capitalizeFirst(@NonNull String value) {
            if (value.isEmpty()) {
                return value;
            }
            return value.substring(0, 1).toUpperCase(Locale.FRENCH) + value.substring(1);
        }
    }
}
