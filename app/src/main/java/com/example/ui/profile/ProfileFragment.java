package com.example.ui.profile;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.MainActivity;
import com.example.R;
import com.example.adapter.CategoryChipAdapter;
import com.example.data.model.Episode;
import com.example.data.model.ListeningHistory;
import com.example.data.repository.AuthSessionState;
import com.example.data.repository.UserPreferencesRepository;
import com.example.databinding.DialogBadgesBinding;
import com.example.databinding.DialogEditProfileBinding;
import com.example.databinding.DialogSettingsBinding;
import com.example.databinding.FragmentProfileBinding;
import com.example.databinding.ItemCategoryChipBinding;
import com.example.ui.DiscoverViewModel;
import com.example.ui.auth.AuthViewModel;
import com.example.ui.player.AudioPlaybackManager;
import com.example.utils.InputValidator;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fragment de l'écran Profil affichant l'identité de l'utilisateur connecté,
 * ses statistiques, ses badges, ses thèmes favoris, les paramètres de lecture
 * et le bouton de déconnexion.
 */
public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private DiscoverViewModel discoverViewModel;
    private AuthViewModel authViewModel;

    @Nullable
    private DialogSettingsBinding activeSettingsBinding;
    private boolean isSyncingSettingsSwitch = false;

    public static ProfileFragment newInstance() {
        return new ProfileFragment();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ViewModelProvider provider = new ViewModelProvider(requireActivity());
        discoverViewModel = provider.get(DiscoverViewModel.class);
        authViewModel = provider.get(AuthViewModel.class);

        setupActions();
        observeViewModels();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        activeSettingsBinding = null;
        binding = null;
    }

    private void setupActions() {
        binding.profileEditButton.setOnClickListener(v -> showEditProfileDialog());
        binding.profileStatBadgesCard.setOnClickListener(v -> showBadgesDialog());
        binding.profileMenuSettings.setOnClickListener(v -> showSettingsDialog());
        binding.profileMenuHelp.setOnClickListener(v -> showHelpDialog());
        binding.profileMenuAbout.setOnClickListener(v -> showAboutDialog());
        binding.profileLogoutButton.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).performLogout();
            }
        });
    }

    private void observeViewModels() {
        discoverViewModel.getUserName().observe(getViewLifecycleOwner(), name -> {
            if (binding != null) {
                binding.profileDisplayNameText.setText(name != null ? name : "Explorateur");
            }
        });

        authViewModel.getSessionState().observe(getViewLifecycleOwner(), session -> {
            if (binding == null) {
                return;
            }
            if (session instanceof AuthSessionState.Authenticated) {
                String username = ((AuthSessionState.Authenticated) session).user.username;
                binding.profileConnectedUsernameChip.setVisibility(View.VISIBLE);
                binding.profileConnectedUsernameChip.setText("@" + username);
            } else {
                binding.profileConnectedUsernameChip.setVisibility(View.GONE);
            }
        });

        discoverViewModel.getFavoriteEpisodes().observe(getViewLifecycleOwner(), unused -> renderStats());
        discoverViewModel.getProgressMap().observe(getViewLifecycleOwner(), unused -> renderStats());
        discoverViewModel.getAllListeningHistory().observe(getViewLifecycleOwner(), unused -> {
            renderStats();
            refreshSettingsDialogIfOpen();
        });

        discoverViewModel.getPreferredTopics().observe(getViewLifecycleOwner(), topics -> {
            renderStats();
            renderTopicsChips(topics != null ? topics : UserPreferencesRepository.DEFAULT_TOPICS);
        });

        AudioPlaybackManager pm = discoverViewModel.getPlaybackManager();
        pm.getTtsEnabled().observe(getViewLifecycleOwner(), unused -> refreshSettingsDialogIfOpen());
        pm.getPlaybackSpeed().observe(getViewLifecycleOwner(), unused -> refreshSettingsDialogIfOpen());
    }

    private int computeListenedCount() {
        Map<Long, Integer> progressMap = discoverViewModel.getProgressMap().getValue();
        List<ListeningHistory> history = discoverViewModel.getAllListeningHistory().getValue();
        Set<Long> distinctIds = new HashSet<>();
        if (progressMap != null) {
            for (Map.Entry<Long, Integer> entry : progressMap.entrySet()) {
                if (entry.getValue() != null && entry.getValue() > 0) {
                    distinctIds.add(entry.getKey());
                }
            }
        }
        if (history != null) {
            for (ListeningHistory item : history) {
                distinctIds.add(item.episodeId);
            }
        }
        return distinctIds.size();
    }

    private int computeFavoritesCount() {
        List<Episode> favs = discoverViewModel.getFavoriteEpisodes().getValue();
        return favs != null ? favs.size() : 0;
    }

    private int computeTopicsCount() {
        Set<String> topics = discoverViewModel.getPreferredTopics().getValue();
        return topics != null ? topics.size() : UserPreferencesRepository.DEFAULT_TOPICS.size();
    }

    private void renderStats() {
        if (binding == null) {
            return;
        }
        int listened = computeListenedCount();
        int favorites = computeFavoritesCount();
        int topicsCount = computeTopicsCount();

        int unlockedBadges = 0;
        if (listened >= 1) unlockedBadges++;
        if (listened >= 2) unlockedBadges++;
        if (favorites > 0) unlockedBadges++;
        if (topicsCount >= 3) unlockedBadges++;

        binding.profileStatListenedValue.setText(String.valueOf(listened));
        binding.profileStatBadgesValue.setText(unlockedBadges + "/4");
        binding.profileStatFavoritesValue.setText(String.valueOf(favorites));
    }

    private void renderTopicsChips(@NonNull Set<String> preferredTopics) {
        if (binding == null) {
            return;
        }
        binding.profileTopicsChipGroup.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (String topic : UserPreferencesRepository.AVAILABLE_TOPICS) {
            ItemCategoryChipBinding chipBinding = ItemCategoryChipBinding.inflate(
                    inflater,
                    binding.profileTopicsChipGroup,
                    false
            );
            boolean isSelected = preferredTopics.contains(topic);
            CategoryChipAdapter.ChipViewHolder.bindCategoryChipView(chipBinding, topic, isSelected);
            chipBinding.chipRoot.setOnClickListener(v -> discoverViewModel.togglePreferredTopic(topic));
            binding.profileTopicsChipGroup.addView(chipBinding.getRoot());
        }
    }

    private void showEditProfileDialog() {
        DialogEditProfileBinding dialogBinding = DialogEditProfileBinding.inflate(getLayoutInflater());
        String currentName = discoverViewModel.getUserName().getValue();
        if (currentName == null) {
            currentName = "";
        }
        dialogBinding.editProfileNameInput.setText(currentName);
        dialogBinding.editProfileNameInput.setSelection(currentName.length());

        AlertDialog dialog = new MaterialAlertDialogBuilder(
                requireContext(),
                R.style.ThemeOverlay_Discover_MaterialAlertDialog
        )
                .setTitle(R.string.profile_edit_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button saveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Runnable validateInput = () -> {
                CharSequence text = dialogBinding.editProfileNameInput.getText();
                String candidate = text != null ? text.toString() : "";
                String error = InputValidator.validateProfileName(candidate);
                dialogBinding.editProfileNameLayout.setError(error);
                saveButton.setEnabled(error == null);
            };
            validateInput.run();

            dialogBinding.editProfileNameInput.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    validateInput.run();
                }

                @Override
                public void afterTextChanged(Editable s) {
                }
            });

            saveButton.setOnClickListener(v -> {
                CharSequence text = dialogBinding.editProfileNameInput.getText();
                String candidate = text != null ? text.toString() : "";
                String error = InputValidator.validateProfileName(candidate);
                if (error == null) {
                    discoverViewModel.updateUserName(candidate.trim());
                    dialog.dismiss();
                } else {
                    dialogBinding.editProfileNameLayout.setError(error);
                }
            });
        });

        dialog.show();
    }

    private void showBadgesDialog() {
        DialogBadgesBinding badgesBinding = DialogBadgesBinding.inflate(getLayoutInflater());

        int listened = computeListenedCount();
        int favorites = computeFavoritesCount();
        int topicsCount = computeTopicsCount();

        boolean b1 = listened >= 1;
        boolean b2 = listened >= 2;
        boolean b3 = favorites > 0;
        boolean b4 = topicsCount >= 3;

        int unlockedCount = (b1 ? 1 : 0) + (b2 ? 1 : 0) + (b3 ? 1 : 0) + (b4 ? 1 : 0);

        styleBadgeRow(badgesBinding.badgeRow1, badgesBinding.badgeIcon1, badgesBinding.badgeTitle1, b1);
        styleBadgeRow(badgesBinding.badgeRow2, badgesBinding.badgeIcon2, badgesBinding.badgeTitle2, b2);
        styleBadgeRow(badgesBinding.badgeRow3, badgesBinding.badgeIcon3, badgesBinding.badgeTitle3, b3);
        styleBadgeRow(badgesBinding.badgeRow4, badgesBinding.badgeIcon4, badgesBinding.badgeTitle4, b4);

        new MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Discover_MaterialAlertDialog)
                .setTitle("Vos badges (" + unlockedCount + "/4)")
                .setView(badgesBinding.getRoot())
                .setPositiveButton(R.string.action_close, null)
                .show();
    }

    private void styleBadgeRow(
            @NonNull View row,
            @NonNull android.widget.ImageView icon,
            @NonNull TextView title,
            boolean unlocked
    ) {
        row.setBackgroundResource(
                unlocked ? R.drawable.bg_resume_card : R.drawable.bg_item_container_12
        );
        icon.setImageResource(unlocked ? R.drawable.ic_check_circle : R.drawable.ic_lock);
        int iconColor = ContextCompat.getColor(
                requireContext(),
                unlocked ? R.color.discover_lavender : R.color.discover_text_muted
        );
        ImageViewCompat.setImageTintList(icon, ColorStateList.valueOf(iconColor));
        title.setTextColor(ContextCompat.getColor(
                requireContext(),
                unlocked ? R.color.discover_text_primary : R.color.discover_text_muted
        ));
    }

    private void showSettingsDialog() {
        activeSettingsBinding = DialogSettingsBinding.inflate(getLayoutInflater());
        AudioPlaybackManager pm = discoverViewModel.getPlaybackManager();

        refreshSettingsDialogIfOpen();

        activeSettingsBinding.settingsTtsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!isSyncingSettingsSwitch) {
                pm.toggleTts();
            }
        });

        activeSettingsBinding.settingsSpeed10.setOnClickListener(v -> {
            pm.setSpeed(1.0f);
            refreshSettingsDialogIfOpen();
        });
        activeSettingsBinding.settingsSpeed125.setOnClickListener(v -> {
            pm.setSpeed(1.25f);
            refreshSettingsDialogIfOpen();
        });
        activeSettingsBinding.settingsSpeed15.setOnClickListener(v -> {
            pm.setSpeed(1.5f);
            refreshSettingsDialogIfOpen();
        });

        activeSettingsBinding.settingsClearHistoryButton.setOnClickListener(v -> {
            discoverViewModel.clearListeningHistory();
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(
                requireContext(),
                R.style.ThemeOverlay_Discover_MaterialAlertDialog
        )
                .setTitle(R.string.profile_menu_settings)
                .setView(activeSettingsBinding.getRoot())
                .setPositiveButton(R.string.action_close, null)
                .create();

        dialog.setOnDismissListener(d -> activeSettingsBinding = null);
        dialog.show();
    }

    private void refreshSettingsDialogIfOpen() {
        if (activeSettingsBinding == null || binding == null) {
            return;
        }
        AudioPlaybackManager pm = discoverViewModel.getPlaybackManager();
        boolean ttsEnabled = Boolean.TRUE.equals(pm.getTtsEnabled().getValue());
        Float speedObj = pm.getPlaybackSpeed().getValue();
        float speed = speedObj != null ? speedObj : 1.0f;

        List<ListeningHistory> history = discoverViewModel.getAllListeningHistory().getValue();
        int historyCount = history != null ? history.size() : 0;

        isSyncingSettingsSwitch = true;
        activeSettingsBinding.settingsTtsSwitch.setChecked(ttsEnabled);
        isSyncingSettingsSwitch = false;

        styleSpeedChip(activeSettingsBinding.settingsSpeed10, Math.abs(speed - 1.0f) < 0.05f);
        styleSpeedChip(activeSettingsBinding.settingsSpeed125, Math.abs(speed - 1.25f) < 0.05f);
        styleSpeedChip(activeSettingsBinding.settingsSpeed15, Math.abs(speed - 1.5f) < 0.05f);

        boolean hasHistory = historyCount > 0;
        activeSettingsBinding.settingsClearHistoryButton.setEnabled(hasHistory);
        activeSettingsBinding.settingsClearHistoryButton.setText(
                "Effacer l'historique d'écoute (" + historyCount + ")"
        );
        int textColor = ContextCompat.getColor(
                requireContext(),
                hasHistory ? R.color.discover_text_primary : R.color.discover_text_muted
        );
        int iconColor = ContextCompat.getColor(
                requireContext(),
                hasHistory ? R.color.discover_lavender_light : R.color.discover_text_muted
        );
        activeSettingsBinding.settingsClearHistoryButton.setTextColor(textColor);
        activeSettingsBinding.settingsClearHistoryButton.setIconTint(ColorStateList.valueOf(iconColor));
    }

    private void styleSpeedChip(@NonNull TextView chip, boolean selected) {
        chip.setBackgroundResource(
                selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip_unselected
        );
        chip.setTextColor(ContextCompat.getColor(
                requireContext(),
                selected ? R.color.discover_background : R.color.discover_text_primary
        ));
    }

    private void showHelpDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_help_faq, null);
        new MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Discover_MaterialAlertDialog)
                .setTitle(R.string.profile_menu_help)
                .setView(dialogView)
                .setPositiveButton("Compris", null)
                .show();
    }

    private void showAboutDialog() {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_about, null);
        new MaterialAlertDialogBuilder(requireContext(), R.style.ThemeOverlay_Discover_MaterialAlertDialog)
                .setTitle(R.string.app_name)
                .setView(dialogView)
                .setPositiveButton(R.string.action_close, null)
                .show();
    }
}
