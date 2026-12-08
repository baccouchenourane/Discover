package com.example.ui.player;

import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.R;
import com.example.adapter.AiChatMessageAdapter;
import com.example.adapter.AiChatSuggestionAdapter;
import com.example.data.model.Episode;
import com.example.databinding.BottomSheetAiChatBinding;
import com.example.ui.DiscoverViewModel;
import com.example.utils.AiChatMessage;
import com.example.utils.InputValidator;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Feuille modale inférieure de dialogue avec l'assistant IA contextuel (« Demander à l'IA »),
 * ancrée sur les visuels et la transcription de l'épisode en cours.
 */
public class EpisodeAiChatBottomSheet extends BottomSheetDialogFragment {

    @Nullable
    private BottomSheetAiChatBinding binding;
    private DiscoverViewModel discoverViewModel;
    private AiChatSuggestionAdapter suggestionAdapter;
    private AiChatMessageAdapter messageAdapter;

    private boolean isLoading = false;
    @Nullable
    private Long boundEpisodeId = null;

    @NonNull
    public static EpisodeAiChatBottomSheet newInstance() {
        return new EpisodeAiChatBottomSheet();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = BottomSheetAiChatBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() instanceof BottomSheetDialog) {
            BottomSheetDialog dialog = (BottomSheetDialog) getDialog();
            FrameLayout bottomSheet =
                    dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                bottomSheet.setBackgroundResource(android.R.color.transparent);
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        discoverViewModel = new ViewModelProvider(requireActivity()).get(DiscoverViewModel.class);

        setupRecyclerViews();
        setupListeners();
        observeChatState();
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        if (discoverViewModel != null && discoverViewModel.getChatEpisode().getValue() != null) {
            discoverViewModel.closeEpisodeChat();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void setupRecyclerViews() {
        if (binding == null) {
            return;
        }
        suggestionAdapter = new AiChatSuggestionAdapter(suggestion -> {
            if (binding != null) {
                binding.chatInputLayout.setError(null);
            }
            discoverViewModel.sendChatMessage(suggestion);
        });
        binding.chatSuggestionsRecycler.setLayoutManager(
                new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
        );
        binding.chatSuggestionsRecycler.setAdapter(suggestionAdapter);

        messageAdapter = new AiChatMessageAdapter();
        LinearLayoutManager messagesLayoutManager = new LinearLayoutManager(requireContext());
        messagesLayoutManager.setStackFromEnd(true);
        binding.chatMessagesRecycler.setLayoutManager(messagesLayoutManager);
        binding.chatMessagesRecycler.setAdapter(messageAdapter);
    }

    private void setupListeners() {
        if (binding == null) {
            return;
        }
        binding.chatCloseButton.setOnClickListener(v -> dismissAllowingStateLoss());
        binding.chatClearButton.setOnClickListener(v -> discoverViewModel.clearEpisodeChat());
        binding.chatRetryButton.setOnClickListener(v -> discoverViewModel.retryLastChatMessage());
        binding.chatSendButton.setOnClickListener(v -> submitQuestion());

        binding.chatInputEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submitQuestion();
                return true;
            }
            return false;
        });

        binding.chatInputEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (binding != null) {
                    binding.chatInputLayout.setError(null);
                    updateSendButtonState();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void observeChatState() {
        discoverViewModel.getChatEpisode().observe(getViewLifecycleOwner(), episode -> {
            if (episode == null) {
                dismissAllowingStateLoss();
                return;
            }
            bindEpisodeHeader(episode);
        });

        discoverViewModel.getChatMessages().observe(getViewLifecycleOwner(), messages -> {
            if (binding == null) {
                return;
            }
            List<AiChatMessage> safeMessages = messages != null ? messages : Collections.emptyList();
            boolean hasMessages = !safeMessages.isEmpty();

            binding.chatClearButton.setVisibility(hasMessages ? View.VISIBLE : View.GONE);
            binding.chatEmptyCard.setVisibility(hasMessages ? View.GONE : View.VISIBLE);
            binding.chatMessagesRecycler.setVisibility(hasMessages ? View.VISIBLE : View.GONE);

            messageAdapter.submitList(safeMessages, () -> {
                if (binding != null && hasMessages) {
                    binding.chatMessagesRecycler.scrollToPosition(safeMessages.size() - 1);
                }
            });
        });

        discoverViewModel.getIsChatLoading().observe(getViewLifecycleOwner(), loading -> {
            isLoading = Boolean.TRUE.equals(loading);
            suggestionAdapter.setInteractionEnabled(!isLoading);
            updateSendButtonState();
        });

        discoverViewModel.getChatError().observe(getViewLifecycleOwner(), error -> {
            if (binding == null) {
                return;
            }
            if (error != null && !error.trim().isEmpty()) {
                binding.chatErrorBanner.setVisibility(View.VISIBLE);
                binding.chatErrorText.setText(error);
            } else {
                binding.chatErrorBanner.setVisibility(View.GONE);
            }
        });
    }

    private void bindEpisodeHeader(@NonNull Episode episode) {
        if (binding == null) {
            return;
        }
        binding.chatEpisodeTitleText.setText(episode.title);
        binding.chatEmptyDescription.setText(
                "L'assistant s'appuie sur la narration, les notions scientifiques/historiques et les visuels documentés de « "
                        + episode.title
                        + " » pour vous répondre simplement."
        );

        if (boundEpisodeId == null || boundEpisodeId != episode.id) {
            boundEpisodeId = episode.id;
            suggestionAdapter.submitSuggestions(buildSuggestionsForEpisode(episode.id));
        }
        updateSendButtonState();
    }

    private void submitQuestion() {
        if (binding == null || isLoading) {
            return;
        }
        CharSequence rawChars = binding.chatInputEditText.getText();
        String rawText = rawChars != null ? rawChars.toString() : "";
        String validationError = InputValidator.validateChatQuestion(rawText);
        if (validationError != null) {
            binding.chatInputLayout.setError(validationError);
            return;
        }
        binding.chatInputLayout.setError(null);
        binding.chatInputEditText.setText("");
        discoverViewModel.sendChatMessage(rawText.trim());
    }

    private void updateSendButtonState() {
        if (binding == null) {
            return;
        }
        CharSequence text = binding.chatInputEditText.getText();
        boolean canSend = text != null && !text.toString().trim().isEmpty() && !isLoading;

        binding.chatSendButton.setEnabled(canSend);
        binding.chatSendButton.setBackgroundResource(
                canSend ? R.drawable.bg_circle_lavender : R.drawable.bg_circle_surface_border
        );
        int iconTint = ContextCompat.getColor(
                requireContext(),
                canSend ? R.color.discover_background : R.color.discover_text_muted
        );
        ImageViewCompat.setImageTintList(binding.chatSendButton, ColorStateList.valueOf(iconTint));
    }

    @NonNull
    private static List<String> buildSuggestionsForEpisode(long episodeId) {
        if (episodeId == 1L) {
            return Arrays.asList(
                    "Explique-moi l'effet McGurk simplement",
                    "Différence Système 1 et Système 2 ?",
                    "Comment contrer le biais de confirmation ?"
            );
        } else if (episodeId == 2L) {
            return Arrays.asList(
                    "Qu'est-ce que le Fond Diffus Cosmologique ?",
                    "Pourquoi l'inflation cosmique est-elle importante ?",
                    "Que découvre James Webb ?"
            );
        } else if (episodeId == 3L) {
            return Arrays.asList(
                    "Que signifie l'Eudaimonia d'Aristote ?",
                    "Résume la citadelle intérieure stoïcienne",
                    "Quel est le paradoxe hédoniste ?"
            );
        } else if (episodeId == 4L) {
            return Arrays.asList(
                    "Comment Ératosthène a mesuré la Terre ?",
                    "À quoi servaient les Pinakes ?",
                    "Qui était Hypatie d'Alexandrie ?"
            );
        }
        return Arrays.asList(
                "Résume les idées clés de cet épisode",
                "Explique ce sujet simplement"
        );
    }
}
