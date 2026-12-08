package com.example.ui.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * État immuable du formulaire de connexion et d'inscription locale.
 */
public final class AuthUiState {

    @NonNull
    public final AuthMode mode;
    @NonNull
    public final String username;
    @NonNull
    public final String password;
    public final boolean isPasswordVisible;
    @Nullable
    public final String usernameError;
    @Nullable
    public final String passwordError;
    @Nullable
    public final String generalError;
    public final boolean isLoading;

    public AuthUiState() {
        this(AuthMode.LOGIN, "", "", false, null, null, null, false);
    }

    public AuthUiState(
            @NonNull AuthMode mode,
            @NonNull String username,
            @NonNull String password,
            boolean isPasswordVisible,
            @Nullable String usernameError,
            @Nullable String passwordError,
            @Nullable String generalError,
            boolean isLoading
    ) {
        this.mode = mode;
        this.username = username;
        this.password = password;
        this.isPasswordVisible = isPasswordVisible;
        this.usernameError = usernameError;
        this.passwordError = passwordError;
        this.generalError = generalError;
        this.isLoading = isLoading;
    }

    @NonNull
    public AuthUiState withMode(@NonNull AuthMode newMode) {
        return new AuthUiState(newMode, username, password, isPasswordVisible, null, null, null, false);
    }

    @NonNull
    public AuthUiState withUsername(@NonNull String newUsername) {
        return new AuthUiState(mode, newUsername, password, isPasswordVisible, null, passwordError, null, isLoading);
    }

    @NonNull
    public AuthUiState withPassword(@NonNull String newPassword) {
        return new AuthUiState(mode, username, newPassword, isPasswordVisible, usernameError, null, null, isLoading);
    }

    @NonNull
    public AuthUiState withPasswordVisible(boolean visible) {
        return new AuthUiState(mode, username, password, visible, usernameError, passwordError, generalError, isLoading);
    }

    @NonNull
    public AuthUiState withLoading() {
        return new AuthUiState(mode, username, password, isPasswordVisible, null, null, null, true);
    }

    @NonNull
    public AuthUiState withFieldErrors(
            @Nullable String newUsernameError,
            @Nullable String newPasswordError,
            @Nullable String newGeneralError
    ) {
        return new AuthUiState(
                mode,
                username,
                password,
                isPasswordVisible,
                newUsernameError,
                newPasswordError,
                newGeneralError,
                false
        );
    }
}
