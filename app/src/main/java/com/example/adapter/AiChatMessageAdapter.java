package com.example.adapter;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.example.R;
import com.example.databinding.ItemChatMessageBinding;
import com.example.utils.AiChatMessage;

/**
 * Adaptateur des bulles de conversation utilisateur / assistant IA avec indicateur de streaming.
 */
public class AiChatMessageAdapter
        extends ListAdapter<AiChatMessage, AiChatMessageAdapter.MessageViewHolder> {

    private static final DiffUtil.ItemCallback<AiChatMessage> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<AiChatMessage>() {
                @Override
                public boolean areItemsTheSame(@NonNull AiChatMessage oldItem, @NonNull AiChatMessage newItem) {
                    return oldItem.id.equals(newItem.id);
                }

                @Override
                public boolean areContentsTheSame(@NonNull AiChatMessage oldItem, @NonNull AiChatMessage newItem) {
                    return oldItem.isUser == newItem.isUser
                            && oldItem.isStreaming == newItem.isStreaming
                            && oldItem.text.equals(newItem.text);
                }
            };

    public AiChatMessageAdapter() {
        super(DIFF_CALLBACK);
    }

    @NonNull
    @Override
    public MessageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemChatMessageBinding binding = ItemChatMessageBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new MessageViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull MessageViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    static final class MessageViewHolder extends RecyclerView.ViewHolder {

        private final ItemChatMessageBinding binding;

        MessageViewHolder(@NonNull ItemChatMessageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull AiChatMessage message) {
            FrameLayout.LayoutParams params =
                    (FrameLayout.LayoutParams) binding.chatBubbleContainer.getLayoutParams();
            params.gravity = message.isUser ? Gravity.END : Gravity.START;
            binding.chatBubbleContainer.setLayoutParams(params);

            binding.chatBubbleContainer.setBackgroundResource(
                    message.isUser ? R.drawable.bg_chat_bubble_user : R.drawable.bg_chat_bubble_ai
            );

            if (!message.text.isEmpty()) {
                binding.chatMessageText.setVisibility(View.VISIBLE);
                binding.chatMessageText.setText(message.text);
            } else {
                binding.chatMessageText.setVisibility(View.GONE);
            }

            if (message.isStreaming) {
                binding.chatStreamingIndicator.setVisibility(View.VISIBLE);
                binding.chatStreamingLabel.setText(
                        message.text.isEmpty() ? "Réflexion en cours..." : "Rédaction en cours..."
                );
            } else {
                binding.chatStreamingIndicator.setVisibility(View.GONE);
            }
        }
    }
}
