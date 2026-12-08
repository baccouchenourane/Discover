package com.example.data.model;

import androidx.annotation.NonNull;

/**
 * Segment de transcription temporelle utilisé pour les sous-titres karaoké et l'assistant IA.
 */
public class TranscriptSegment {

    public final long episodeId;
    public final int startSeconds;
    public final int endSeconds;

    @NonNull
    public final String text;

    public TranscriptSegment(long episodeId, int startSeconds, int endSeconds, @NonNull String text) {
        this.episodeId = episodeId;
        this.startSeconds = startSeconds;
        this.endSeconds = endSeconds;
        this.text = text;
    }
}
