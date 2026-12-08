package com.example;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;
import com.bumptech.glide.Glide;
import com.example.data.model.Episode;
import com.example.data.model.VisualResource;
import com.example.data.repository.AuthSessionState;
import com.example.databinding.ActivityMainBinding;
import com.example.databinding.ViewMiniPlayerBinding;
import com.example.ui.DiscoverTab;
import com.example.ui.DiscoverViewModel;
import com.example.ui.Screen;
import com.example.ui.auth.AuthFragment;
import com.example.ui.auth.AuthViewModel;
import com.example.ui.explore.CatalogFragment;
import com.example.ui.explore.EpisodeDetailFragment;
import com.example.ui.explore.GalleryFragment;
import com.example.ui.home.HomeFragment;
import com.example.ui.library.CollectionFragment;
import com.example.ui.player.AudioPlaybackManager;
import com.example.ui.player.EpisodeAiChatBottomSheet;
import com.example.ui.player.PlayerFragment;
import com.example.ui.player.VisualInspectionDialogFragment;
import com.example.ui.profile.ProfileFragment;
import com.example.utils.AppCheckHelper;
import com.example.utils.FormatUtils;

/**
 * Activité principale de l'application DISCOVER.
 * Initialise App Check, gère la session utilisateur, héberge la navigation par onglets
 * (BottomNavigationView + Fragments), le mini-lecteur flottant et les écrans secondaires.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG_AUTH_FRAGMENT = "fragment_auth";
    private static final String TAG_VISUAL_DIALOG = "dialog_visual_inspection";
    private static final String TAG_AI_CHAT_SHEET = "sheet_ai_chat";
    private static final String TAG_SECONDARY_SCREEN = "fragment_secondary";

    private ActivityMainBinding binding;
    private DiscoverViewModel discoverViewModel;
    private AuthViewModel authViewModel;

    private boolean isUpdatingBottomNav = false;
    private boolean mainObserversAttached = false;
    private String lastSecondarySignature = "";

    private final OnBackPressedCallback backPressedCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            if (discoverViewModel != null) {
                discoverViewModel.navigateBack();
            }
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Initialiser App Check avec l'Intent de lancement avant tout appel Firebase
        AppCheckHelper.configureAppCheck(this, getIntent());

        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        discoverViewModel = new ViewModelProvider(this).get(DiscoverViewModel.class);
        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        getOnBackPressedDispatcher().addCallback(this, backPressedCallback);

        applyWindowInsets();
        setupBottomNavigation();
        setupMiniPlayerInteractions();
        observeSessionState();
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        AppCheckHelper.configureAppCheck(this, intent);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (discoverViewModel != null) {
            discoverViewModel.savePlaybackProgressNow();
        }
    }

    /**
     * Déconnecte l'utilisateur actif après mise en pause du lecteur et sauvegarde de progression.
     */
    public void performLogout() {
        if (discoverViewModel != null) {
            discoverViewModel.getPlaybackManager().pause();
            discoverViewModel.savePlaybackProgressNow();
            while (discoverViewModel.navigateBack()) {
                // Revenir jusqu'à l'écran principal avant la déconnexion
            }
            discoverViewModel.setTab(DiscoverTab.HOME);
        }
        if (authViewModel != null) {
            authViewModel.logout();
        }
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.tabFragmentContainer, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });

        ViewCompat.setOnApplyWindowInsetsListener(binding.secondaryFragmentContainer, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    private void observeSessionState() {
        authViewModel.getSessionState().observe(this, session -> {
            if (session instanceof AuthSessionState.Loading) {
                binding.loadingContainer.setVisibility(View.VISIBLE);
                binding.authFragmentContainer.setVisibility(View.GONE);
                binding.mainAppContainer.setVisibility(View.GONE);
                backPressedCallback.setEnabled(false);
            } else if (session instanceof AuthSessionState.Unauthenticated) {
                binding.loadingContainer.setVisibility(View.GONE);
                binding.authFragmentContainer.setVisibility(View.VISIBLE);
                binding.mainAppContainer.setVisibility(View.GONE);
                backPressedCallback.setEnabled(false);
                dismissGlobalOverlays();
                showAuthFragment();
            } else if (session instanceof AuthSessionState.Authenticated) {
                binding.loadingContainer.setVisibility(View.GONE);
                binding.authFragmentContainer.setVisibility(View.GONE);
                binding.mainAppContainer.setVisibility(View.VISIBLE);
                removeAuthFragmentIfPresent();
                ensureMainObserversAttached();
            }
        });
    }

    private void showAuthFragment() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.findFragmentByTag(TAG_AUTH_FRAGMENT) == null) {
            fm.beginTransaction()
                    .replace(R.id.authFragmentContainer, AuthFragment.newInstance(), TAG_AUTH_FRAGMENT)
                    .commit();
        }
    }

    private void removeAuthFragmentIfPresent() {
        FragmentManager fm = getSupportFragmentManager();
        Fragment authFragment = fm.findFragmentByTag(TAG_AUTH_FRAGMENT);
        if (authFragment != null) {
            fm.beginTransaction().remove(authFragment).commit();
        }
    }

    private void ensureMainObserversAttached() {
        if (mainObserversAttached) {
            return;
        }
        mainObserversAttached = true;

        discoverViewModel.getCurrentTab().observe(this, tab -> {
            if (tab != null) {
                renderTab(tab);
            }
        });

        discoverViewModel.getCurrentScreen().observe(this, screen -> {
            if (screen != null) {
                renderScreen(screen);
            }
        });

        // Observation du mini-lecteur flottant
        AudioPlaybackManager pm = discoverViewModel.getPlaybackManager();
        pm.getCurrentEpisode().observe(this, unused -> updateMiniPlayerUi());
        pm.getIsPlaying().observe(this, unused -> updateMiniPlayerUi());
        pm.getCurrentPositionSeconds().observe(this, unused -> updateMiniPlayerUi());
        pm.getDurationSeconds().observe(this, unused -> updateMiniPlayerUi());
        pm.getActiveVisual().observe(this, unused -> updateMiniPlayerUi());
        pm.getIsShowingCover().observe(this, unused -> updateMiniPlayerUi());

        // Dialogue global d'inspection de visuel
        discoverViewModel.getInspectedVisual().observe(this, this::syncVisualInspectionDialog);

        // Feuille inférieure globale « Demander à l'IA »
        discoverViewModel.getChatEpisode().observe(this, this::syncAiChatBottomSheet);
    }

    private void setupBottomNavigation() {
        binding.bottomNavigationView.setOnItemSelectedListener(item -> {
            if (isUpdatingBottomNav) {
                return true;
            }
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                discoverViewModel.setTab(DiscoverTab.HOME);
                return true;
            } else if (itemId == R.id.nav_catalog) {
                discoverViewModel.setTab(DiscoverTab.CATALOG);
                return true;
            } else if (itemId == R.id.nav_collection) {
                discoverViewModel.setTab(DiscoverTab.COLLECTION);
                return true;
            } else if (itemId == R.id.nav_profile) {
                discoverViewModel.setTab(DiscoverTab.PROFILE);
                return true;
            }
            return false;
        });
    }

    private void renderTab(@NonNull DiscoverTab tab) {
        isUpdatingBottomNav = true;
        int menuItemId;
        switch (tab) {
            case CATALOG:
                menuItemId = R.id.nav_catalog;
                break;
            case COLLECTION:
                menuItemId = R.id.nav_collection;
                break;
            case PROFILE:
                menuItemId = R.id.nav_profile;
                break;
            case HOME:
            default:
                menuItemId = R.id.nav_home;
                break;
        }
        if (binding.bottomNavigationView.getSelectedItemId() != menuItemId) {
            binding.bottomNavigationView.setSelectedItemId(menuItemId);
        }
        isUpdatingBottomNav = false;

        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction();
        String targetTag = "tab_" + tab.name();

        for (DiscoverTab candidate : DiscoverTab.values()) {
            String tag = "tab_" + candidate.name();
            Fragment existing = fm.findFragmentByTag(tag);
            if (candidate == tab) {
                if (existing == null) {
                    tx.add(R.id.tabFragmentContainer, createTabFragment(candidate), tag);
                } else {
                    tx.show(existing);
                }
            } else if (existing != null && !existing.isHidden()) {
                tx.hide(existing);
            }
        }
        tx.commitNowAllowingStateLoss();
    }

    @NonNull
    private Fragment createTabFragment(@NonNull DiscoverTab tab) {
        switch (tab) {
            case CATALOG:
                return CatalogFragment.newInstance();
            case COLLECTION:
                return CollectionFragment.newInstance();
            case PROFILE:
                return ProfileFragment.newInstance();
            case HOME:
            default:
                return HomeFragment.newInstance();
        }
    }

    private void renderScreen(@NonNull Screen screen) {
        FragmentManager fm = getSupportFragmentManager();
        if (screen instanceof Screen.MainNav) {
            backPressedCallback.setEnabled(false);
            lastSecondarySignature = "";
            binding.secondaryFragmentContainer.setVisibility(View.GONE);
            Fragment existing = fm.findFragmentByTag(TAG_SECONDARY_SCREEN);
            if (existing != null) {
                fm.beginTransaction().remove(existing).commitAllowingStateLoss();
            }
            return;
        }

        backPressedCallback.setEnabled(true);
        binding.secondaryFragmentContainer.setVisibility(View.VISIBLE);

        String signature;
        Fragment nextFragment;
        if (screen instanceof Screen.EpisodeDetail) {
            long episodeId = ((Screen.EpisodeDetail) screen).episodeId;
            signature = "detail_" + episodeId;
            nextFragment = EpisodeDetailFragment.newInstance(episodeId);
        } else if (screen instanceof Screen.Player) {
            long episodeId = ((Screen.Player) screen).episodeId;
            signature = "player_" + episodeId;
            nextFragment = PlayerFragment.newInstance(episodeId);
        } else if (screen instanceof Screen.Gallery) {
            Screen.Gallery gallery = (Screen.Gallery) screen;
            signature = "gallery_" + gallery.episodeId + "_" + gallery.initialVisualId;
            nextFragment = GalleryFragment.newInstance(gallery.episodeId, gallery.initialVisualId);
        } else {
            return;
        }

        if (!signature.equals(lastSecondarySignature)) {
            lastSecondarySignature = signature;
            fm.beginTransaction()
                    .replace(R.id.secondaryFragmentContainer, nextFragment, TAG_SECONDARY_SCREEN)
                    .commitAllowingStateLoss();
        }
    }

    private void setupMiniPlayerInteractions() {
        ViewMiniPlayerBinding mini = binding.miniPlayerInclude;
        mini.miniPlayerRoot.setOnClickListener(v -> {
            Episode current = discoverViewModel.getPlaybackManager().getCurrentEpisode().getValue();
            if (current != null) {
                discoverViewModel.navigateToPlayer(current.id);
            }
        });
        mini.miniPlayerToggleButton.setOnClickListener(v ->
                discoverViewModel.getPlaybackManager().togglePlayPause()
        );
    }

    private void updateMiniPlayerUi() {
        AudioPlaybackManager pm = discoverViewModel.getPlaybackManager();
        ViewMiniPlayerBinding mini = binding.miniPlayerInclude;

        Episode episode = pm.getCurrentEpisode().getValue();
        if (episode == null) {
            mini.miniPlayerRoot.setVisibility(View.GONE);
            return;
        }
        mini.miniPlayerRoot.setVisibility(View.VISIBLE);

        boolean isPlaying = Boolean.TRUE.equals(pm.getIsPlaying().getValue());
        int posSec = pm.getCurrentPositionSeconds().getValue() != null
                ? pm.getCurrentPositionSeconds().getValue() : 0;
        int durSec = pm.getDurationSeconds().getValue() != null
                ? pm.getDurationSeconds().getValue() : episode.duration;
        VisualResource activeVisual = pm.getActiveVisual().getValue();
        boolean isShowingCover = Boolean.TRUE.equals(pm.getIsShowingCover().getValue());

        int progressPermille = durSec > 0
                ? Math.max(0, Math.min(1000, Math.round((posSec * 1000f) / durSec)))
                : 0;
        mini.miniPlayerProgress.setProgress(progressPermille);
        mini.miniPlayerTitle.setText(episode.title);

        String visualPath;
        if (isShowingCover || activeVisual == null) {
            visualPath = episode.cover_path;
            mini.miniPlayerSubtitle.setText(
                    episode.category
                            + " • " + FormatUtils.formatSeconds(posSec)
                            + " / " + FormatUtils.formatSeconds(durSec)
            );
            mini.miniPlayerSubtitle.setTextColor(
                    ContextCompat.getColor(this, R.color.discover_text_secondary)
            );
        } else {
            visualPath = activeVisual.file_path;
            mini.miniPlayerSubtitle.setText("👁️ " + activeVisual.title);
            mini.miniPlayerSubtitle.setTextColor(
                    ContextCompat.getColor(this, R.color.discover_lavender_light)
            );
        }

        int drawableId = FormatUtils.resolveDrawableId(this, visualPath);
        if (drawableId != 0) {
            Glide.with(this)
                    .load(drawableId)
                    .centerCrop()
                    .into(mini.miniPlayerThumbnail);
        }

        mini.miniPlayerToggleButton.setImageResource(
                isPlaying ? R.drawable.ic_pause : R.drawable.ic_play_arrow
        );
        mini.miniPlayerToggleButton.setContentDescription(isPlaying ? "Pause" : "Lecture");
    }

    private void syncVisualInspectionDialog(@Nullable VisualResource visual) {
        FragmentManager fm = getSupportFragmentManager();
        Fragment existing = fm.findFragmentByTag(TAG_VISUAL_DIALOG);
        if (visual == null) {
            if (existing instanceof VisualInspectionDialogFragment) {
                ((VisualInspectionDialogFragment) existing).dismissAllowingStateLoss();
            }
        } else {
            if (!(existing instanceof VisualInspectionDialogFragment)) {
                VisualInspectionDialogFragment.newInstance()
                        .show(fm, TAG_VISUAL_DIALOG);
            }
        }
    }

    private void syncAiChatBottomSheet(@Nullable Episode episode) {
        FragmentManager fm = getSupportFragmentManager();
        Fragment existing = fm.findFragmentByTag(TAG_AI_CHAT_SHEET);
        if (episode == null) {
            if (existing instanceof EpisodeAiChatBottomSheet) {
                ((EpisodeAiChatBottomSheet) existing).dismissAllowingStateLoss();
            }
        } else {
            if (!(existing instanceof EpisodeAiChatBottomSheet)) {
                EpisodeAiChatBottomSheet.newInstance()
                        .show(fm, TAG_AI_CHAT_SHEET);
            }
        }
    }

    private void dismissGlobalOverlays() {
        syncVisualInspectionDialog(null);
        syncAiChatBottomSheet(null);
    }
}
