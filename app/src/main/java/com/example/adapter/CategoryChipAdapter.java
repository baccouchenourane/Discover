package com.example.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.example.R;
import com.example.databinding.ItemCategoryChipBinding;
import java.util.ArrayList;
import java.util.List;

/**
 * Adaptateur horizontal affichant les pastilles de filtrage par catégorie.
 */
public class CategoryChipAdapter extends RecyclerView.Adapter<CategoryChipAdapter.ChipViewHolder> {

    /**
     * Écouteur de sélection d'une catégorie.
     */
    public interface OnCategorySelectedListener {
        void onCategorySelected(@NonNull String category);
    }

    private final List<String> categories = new ArrayList<>();
    @NonNull
    private final OnCategorySelectedListener listener;
    @NonNull
    private String selectedCategory = "Toutes";

    public CategoryChipAdapter(
            @NonNull List<String> initialCategories,
            @NonNull String initialSelected,
            @NonNull OnCategorySelectedListener listener
    ) {
        this.categories.addAll(initialCategories);
        this.selectedCategory = initialSelected;
        this.listener = listener;
        setHasStableIds(true);
    }

    /**
     * Met à jour la catégorie actuellement sélectionnée sans reconstruire toute la liste.
     */
    public void setSelectedCategory(@NonNull String category) {
        if (selectedCategory.equals(category)) {
            return;
        }
        String previous = selectedCategory;
        selectedCategory = category;

        int prevIndex = categories.indexOf(previous);
        int nextIndex = categories.indexOf(category);
        if (prevIndex >= 0) {
            notifyItemChanged(prevIndex);
        }
        if (nextIndex >= 0) {
            notifyItemChanged(nextIndex);
        }
    }

    @Override
    public long getItemId(int position) {
        return categories.get(position).hashCode();
    }

    @NonNull
    @Override
    public ChipViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCategoryChipBinding binding = ItemCategoryChipBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ChipViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ChipViewHolder holder, int position) {
        String category = categories.get(position);
        boolean isLast = position == categories.size() - 1;
        holder.bind(category, category.equals(selectedCategory), isLast, listener);
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    /**
     * ViewHolder représentant une pastille de catégorie dans un RecyclerView horizontal.
     */
    public static class ChipViewHolder extends RecyclerView.ViewHolder {

        private final ItemCategoryChipBinding binding;

        public ChipViewHolder(@NonNull ItemCategoryChipBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(
                @NonNull String category,
                boolean isSelected,
                boolean isLast,
                @NonNull OnCategorySelectedListener listener
        ) {
            Context context = binding.getRoot().getContext();
            RecyclerView.LayoutParams params =
                    (RecyclerView.LayoutParams) binding.chipRoot.getLayoutParams();
            if (params != null) {
                int spacingPx = Math.round(8f * context.getResources().getDisplayMetrics().density);
                params.setMarginEnd(isLast ? 0 : spacingPx);
                binding.chipRoot.setLayoutParams(params);
            }

            bindCategoryChipView(binding, category, isSelected);
            binding.chipRoot.setOnClickListener(v -> listener.onCategorySelected(category));
        }

        /**
         * Applique le style sélectionné/désélectionné sur le layout {@link ItemCategoryChipBinding},
         * réutilisable également dans le ChipGroup de l'écran Profil.
         */
        public static void bindCategoryChipView(
                @NonNull ItemCategoryChipBinding binding,
                @NonNull String category,
                boolean isSelected
        ) {
            Context context = binding.getRoot().getContext();
            int bgRes = isSelected ? R.drawable.bg_chip_selected : R.drawable.bg_chip_unselected;
            int textColor = ContextCompat.getColor(
                    context,
                    isSelected ? R.color.discover_background : R.color.discover_text_secondary
            );

            binding.chipRoot.setBackgroundResource(bgRes);
            binding.chipLabel.setText(category);
            binding.chipLabel.setTextColor(textColor);
            binding.chipLabel.setTypeface(binding.chipLabel.getTypeface(),
                    isSelected ? Typeface.BOLD : Typeface.NORMAL);

            if ("NASA".equalsIgnoreCase(category)) {
                binding.chipRocketIcon.setVisibility(View.VISIBLE);
                binding.chipDot.setVisibility(View.GONE);
                int iconTint = ContextCompat.getColor(
                        context,
                        isSelected ? R.color.discover_background : R.color.discover_lavender_light
                );
                ImageViewCompat.setImageTintList(
                        binding.chipRocketIcon,
                        ColorStateList.valueOf(iconTint)
                );
            } else {
                binding.chipRocketIcon.setVisibility(View.GONE);
                binding.chipDot.setVisibility(View.VISIBLE);
                binding.chipDot.setBackgroundResource(
                        isSelected ? R.drawable.bg_dot_dark : R.drawable.bg_dot_lavender
                );
            }
        }
    }
}
