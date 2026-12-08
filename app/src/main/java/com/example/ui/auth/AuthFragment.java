package com.example.ui.auth;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.R;
import com.example.databinding.FragmentAuthBinding;

/**
 * Fragment d'authentification locale inspiré de Spotify permettant de se connecter
 * ou de créer un compte protégé par hachage salé PBKDF2-SHA256.
 */
public class AuthFragment extends Fragment {

    private FragmentAuthBinding binding;
    private AuthViewModel authViewModel;
    private boolean isSyncingFromState = false;

    @NonNull
    public static AuthFragment newInstance() {
        return new AuthFragment();
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentAuthBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        authViewModel = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);

        applyWindowInsets();
        setupListeners();

        authViewModel.getUiState().observe(getViewLifecycleOwner(), this::renderState);
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.authScrollView, (v, insets) -> {
            Insets systemAndIme = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime()
            );
            v.setPadding(
                    systemAndIme.left,
                    systemAndIme.top,
                    systemAndIme.right,
                    systemAndIme.bottom
            );
            return insets;
        });
    }

    private void setupListeners() {
        binding.authModeLoginTab.setOnClickListener(v ->
                authViewModel.switchMode(AuthMode.LOGIN)
        );
        binding.authModeRegisterTab.setOnClickListener(v ->
                authViewModel.switchMode(AuthMode.REGISTER)
        );

        binding.authSwitchModeButton.setOnClickListener(v -> {
            AuthUiState current = authViewModel.getUiState().getValue();
            boolean isRegister = current != null && current.mode == AuthMode.REGISTER;
            authViewModel.switchMode(isRegister ? AuthMode.LOGIN : AuthMode.REGISTER);
        });

        binding.authUsernameEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!isSyncingFromState) {
                    authViewModel.onUsernameChange(s != null ? s.toString() : "");
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        binding.authPasswordEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!isSyncingFromState) {
                    authViewModel.onPasswordChange(s != null ? s.toString() : "");
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        binding.authPasswordEditText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                hideKeyboard();
                authViewModel.submit();
                return true;
            }
            return false;
        });

        binding.authSubmitButton.setOnClickListener(v -> {
            hideKeyboard();
            authViewModel.submit();
        });
    }

    private void renderState(@NonNull AuthUiState state) {
        if (binding == null) {
            return;
        }
        boolean isRegisterMode = state.mode == AuthMode.REGISTER;
        Context ctx = requireContext();

        // Mise à jour du sélecteur en pilule Se connecter / Créer un compte
        if (isRegisterMode) {
            binding.authModeLoginTab.setBackground(null);
            binding.authModeLoginTab.setTextColor(
                    ContextCompat.getColor(ctx, R.color.discover_text_secondary)
            );
            binding.authModeRegisterTab.setBackgroundResource(R.drawable.bg_pill_lavender);
            binding.authModeRegisterTab.setTextColor(
                    ContextCompat.getColor(ctx, R.color.discover_background)
            );
        } else {
            binding.authModeLoginTab.setBackgroundResource(R.drawable.bg_pill_lavender);
            binding.authModeLoginTab.setTextColor(
                    ContextCompat.getColor(ctx, R.color.discover_background)
            );
            binding.authModeRegisterTab.setBackground(null);
            binding.authModeRegisterTab.setTextColor(
                    ContextCompat.getColor(ctx, R.color.discover_text_secondary)
            );
        }

        // Titres et libellés contextuels
        binding.authTitleText.setText(
                isRegisterMode ? R.string.auth_title_register : R.string.auth_title_login
        );
        binding.authSubtitleText.setText(
                isRegisterMode ? R.string.auth_subtitle_register : R.string.auth_subtitle_login
        );
        binding.authSwitchModeButton.setText(
                isRegisterMode ? R.string.auth_switch_to_login : R.string.auth_switch_to_register
        );

        // Synchronisation des champs texte sans boucle infinie de TextWatcher
        isSyncingFromState = true;
        String currentUsername = binding.authUsernameEditText.getText() != null
                ? binding.authUsernameEditText.getText().toString()
                : "";
        if (!currentUsername.equals(state.username)) {
            binding.authUsernameEditText.setText(state.username);
            binding.authUsernameEditText.setSelection(state.username.length());
        }
        String currentPassword = binding.authPasswordEditText.getText() != null
                ? binding.authPasswordEditText.getText().toString()
                : "";
        if (!currentPassword.equals(state.password)) {
            binding.authPasswordEditText.setText(state.password);
            binding.authPasswordEditText.setSelection(state.password.length());
        }
        isSyncingFromState = false;

        // Affichage des erreurs de validation et d'authentification
        binding.authUsernameInputLayout.setError(state.usernameError);
        binding.authPasswordInputLayout.setError(state.passwordError);

        if (state.generalError != null && !state.generalError.isEmpty()) {
            binding.authErrorBanner.setVisibility(View.VISIBLE);
            binding.authGeneralErrorText.setText(state.generalError);
        } else {
            binding.authErrorBanner.setVisibility(View.GONE);
        }

        // État de chargement sur le bouton de soumission
        binding.authSubmitButton.setEnabled(!state.isLoading);
        if (state.isLoading) {
            binding.authSubmitButton.setText("");
            binding.authProgressBar.setVisibility(View.VISIBLE);
        } else {
            binding.authProgressBar.setVisibility(View.GONE);
            binding.authSubmitButton.setText(
                    isRegisterMode ? R.string.auth_submit_register : R.string.auth_submit_login
            );
        }
    }

    private void hideKeyboard() {
        View focus = binding != null ? binding.getRoot().findFocus() : null;
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) requireContext()
                    .getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
