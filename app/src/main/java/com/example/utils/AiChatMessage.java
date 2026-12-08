package com.example.utils;

import androidx.annotation.NonNull;

/**
 * Représente un message dans la conversation contextuelle avec l'assistant IA d'un épisode.
 */
public final class AiChatMessage {

    @NonNull
    public final String id;
    public final boolean isUser;
    @NonNull
    public final String text;
    public final boolean isStreaming;

    public AiChatMessage(@NonNull String id, boolean isUser, @NonNull String text, boolean isStreaming) {
        this.id = id;
        this.isUser = isUser;
        this.text = text;
        this.isStreaming = isStreaming;
    }

    @NonNull
    public AiChatMessage copyWith(@NonNull String newText, boolean newStreaming) {
        return new AiChatMessage(id, isUser, newText, newStreaming);
    }
}
