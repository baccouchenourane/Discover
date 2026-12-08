package com.example.adapter;

import android.content.Intent;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.example.R;
import com.example.data.model.VisualResource;
import com.example.databinding.ItemPlayerVisualNoteBinding;
import com.example.utils.FormatUtils;
import java.util.Locale;

/**
 * Adaptateur affichant la liste chronologique complète des notes, crédits, licences
 * et sources dans l'onglet « Notes & Sources » du lecteur.
 */
public class PlayerVisualNoteAdapter
        extends ListAdapter<VisualResource, PlayerVisualNoteAdapter.NoteViewHolder> {

    /**
     * Rappel lorsqu'un utilisateur clique sur l'horodatage d'une note pour y sauter.
     */
    public interface OnNoteTimestampClickListener {
        void onTimestampClicked(@NonNull VisualResource visual);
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

    private final OnNoteTimestampClickListener listener;
    @Nullable
    private Long activeVisualId;
    @ColorInt
    private int accentColor = 0;

    public PlayerVisualNoteAdapter(@NonNull OnNoteTimestampClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    /**
     * Met à jour le visuel actif et la couleur d'accentuation dynamique.
     */
    public void setHighlightState(@Nullable Long activeVisualId, @ColorInt int accentColor) {
        this.activeVisualId = activeVisualId;
        this.accentColor = accentColor;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NoteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPlayerVisualNoteBinding binding = ItemPlayerVisualNoteBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new NoteViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteViewHolder holder, int position) {
        holder.bind(getItem(position), activeVisualId, accentColor, listener);
    }

    static final class NoteViewHolder extends RecyclerView.ViewHolder {

        private final ItemPlayerVisualNoteBinding binding;

        NoteViewHolder(@NonNull ItemPlayerVisualNoteBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(
                @NonNull VisualResource visual,
                @Nullable Long activeVisualId,
                @ColorInt int accentColor,
                @NonNull OnNoteTimestampClickListener listener
        ) {
            boolean isActive = activeVisualId != null && activeVisualId == visual.id;
            int effectiveAccent = accentColor != 0
                    ? accentColor
                    : ContextCompat.getColor(binding.getRoot().getContext(), R.color.discover_lavender);
            int bgDark = ContextCompat.getColor(binding.getRoot().getContext(), R.color.discover_background);
            int surfaceContainer = ContextCompat.getColor(binding.getRoot().getContext(), R.color.discover_surface_container);
            int defaultBorder = ContextCompat.getColor(binding.getRoot().getContext(), R.color.discover_border);
            int mutedText = ContextCompat.getColor(binding.getRoot().getContext(), R.color.discover_text_muted);

            binding.playerNoteCard.setStrokeColor(isActive ? effectiveAccent : defaultBorder);

            float density = binding.getRoot().getResources().getDisplayMetrics().density;
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setCornerRadius(8f * density);
            badgeBg.setColor(isActive ? effectiveAccent : surfaceContainer);
            badgeBg.setStroke(
                    Math.round(1f * density),
                    ColorUtils.setAlphaComponent(effectiveAccent, Math.round(255 * 0.5f))
            );
            binding.noteTimestampBadge.setBackground(badgeBg);
            binding.noteTimestampBadge.setText(FormatUtils.formatSeconds(visual.timestamp));
            binding.noteTimestampBadge.setTextColor(isActive ? bgDark : effectiveAccent);
            binding.noteTimestampBadge.setOnClickListener(v -> listener.onTimestampClicked(visual));

            String typeLabel = capitalizeFirst(visual.type);
            binding.noteTypeStatusText.setText(isActive ? "En cours • " + visual.type : typeLabel);
            binding.noteTypeStatusText.setTextColor(isActive ? effectiveAccent : mutedText);

            binding.noteTitleText.setText(visual.title);
            binding.noteDescriptionText.setText(visual.description);
            binding.noteSourceText.setText("Source : " + visual.source);
            binding.noteCreditLicenseText.setText(
                    "Crédit : " + visual.credit + " • Licence : " + visual.license
            );

            if (!visual.sourceUrl.trim().isEmpty()) {
                binding.noteSourceUrlContainer.setVisibility(View.VISIBLE);
                binding.noteSourceUrlIcon.setColorFilter(effectiveAccent);
                binding.noteSourceUrlText.setTextColor(effectiveAccent);
                binding.noteSourceUrlText.setPaintFlags(
                        binding.noteSourceUrlText.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG
                );
                binding.noteSourceUrlText.setText(visual.sourceUrl);
                binding.noteSourceUrlContainer.setOnClickListener(v -> {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(visual.sourceUrl));
                        v.getContext().startActivity(intent);
                    } catch (Exception ignored) {
                    }
                });
            } else {
                binding.noteSourceUrlContainer.setVisibility(View.GONE);
            }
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
