package com.example.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.databinding.ItemChatSuggestionBinding;
import java.util.ArrayList;
import java.util.List;

/**
 * Adaptateur affichant les suggestions de questions rapides au-dessus du mini-chat IA.
 */
public class AiChatSuggestionAdapter
        extends RecyclerView.Adapter<AiChatSuggestionAdapter.SuggestionViewHolder> {

    /**
     * Rappel lorsqu'une suggestion de question est sélectionnée.
     */
    public interface OnSuggestionClickListener {
        void onSuggestionClicked(@NonNull String suggestion);
    }

    private final List<String> suggestions = new ArrayList<>();
    private final OnSuggestionClickListener listener;
    private boolean interactionEnabled = true;

    public AiChatSuggestionAdapter(@NonNull OnSuggestionClickListener listener) {
        this.listener = listener;
    }

    /**
     * Met à jour la liste des suggestions pour l'épisode affiché.
     */
    public void submitSuggestions(@NonNull List<String> newSuggestions) {
        suggestions.clear();
        suggestions.addAll(newSuggestions);
        notifyDataSetChanged();
    }

    /**
     * Active ou désactive le clic pendant qu'une réponse IA est en cours de génération.
     */
    public void setInteractionEnabled(boolean enabled) {
        this.interactionEnabled = enabled;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SuggestionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemChatSuggestionBinding binding = ItemChatSuggestionBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new SuggestionViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull SuggestionViewHolder holder, int position) {
        String text = suggestions.get(position);
        holder.binding.chatSuggestionText.setText(text);
        holder.binding.chatSuggestionText.setEnabled(interactionEnabled);
        holder.binding.chatSuggestionText.setAlpha(interactionEnabled ? 1.0f : 0.55f);
        holder.binding.chatSuggestionText.setOnClickListener(v -> {
            if (interactionEnabled) {
                listener.onSuggestionClicked(text);
            }
        });
    }

    @Override
    public int getItemCount() {
        return suggestions.size();
    }

    static final class SuggestionViewHolder extends RecyclerView.ViewHolder {
        final ItemChatSuggestionBinding binding;

        SuggestionViewHolder(@NonNull ItemChatSuggestionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
