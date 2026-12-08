package com.example.ui.auth;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.data.repository.AuthErrorField;
import com.example.data.repository.AuthRepository;
import com.example.data.repository.AuthResult;
import com.example.data.repository.AuthSessionState;
import com.example.utils.InputValidator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ViewModel responsable de l'authentification locale (inscription, connexion, déconnexion)
 * et de l'observation de la session persistée.
 */
public class AuthViewModel extends AndroidViewModel {

    private final AuthRepository authRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final MutableLiveData<AuthUiState> uiState = new MutableLiveData<>(new AuthUiState());

    public AuthViewModel(@NonNull Application application) {
        super(application);
        this.authRepository = new AuthRepository(application);
    }

    @NonNull
    public LiveData<AuthSessionState> getSessionState() {
        return authRepository.getSessionState();
    }

    @NonNull
    public LiveData<AuthUiState> getUiState() {
        return uiState;
    }

    @NonNull
    private AuthUiState currentState() {
        AuthUiState state = uiState.getValue();
        return state != null ? state : new AuthUiState();
    }

    /**
     * Bascule entre « Se connecter » et « Créer un compte » en réinitialisant les erreurs.
     */
    public void switchMode(@NonNull AuthMode mode) {
        uiState.setValue(currentState().withMode(mode));
    }

    /**
     * Met à jour le champ nom d'utilisateur et efface l'erreur associée.
     */
    public void onUsernameChange(@NonNull String newValue) {
        AuthUiState current = currentState();
        if (!current.username.equals(newValue) || current.usernameError != null || current.generalError != null) {
            uiState.setValue(current.withUsername(newValue));
        }
    }

    /**
     * Met à jour le champ mot de passe et efface l'erreur associée.
     */
    public void onPasswordChange(@NonNull String newValue) {
        AuthUiState current = currentState();
        if (!current.password.equals(newValue) || current.passwordError != null || current.generalError != null) {
            uiState.setValue(current.withPassword(newValue));
        }
    }

    /**
     * Affiche ou masque le mot de passe en clair.
     */
    public void togglePasswordVisibility() {
        AuthUiState current = currentState();
        uiState.setValue(current.withPasswordVisible(!current.isPasswordVisible));
    }

    /**
     * Valide les champs localement puis exécute l'inscription ou la connexion dans Room en arrière-plan.
     */
    public void submit() {
        AuthUiState current = currentState();
        if (current.isLoading) {
            return;
        }

        String usernameValidation = InputValidator.validateUsername(current.username);
        String passwordValidation = InputValidator.validatePassword(current.password);

        if (usernameValidation != null || passwordValidation != null) {
            uiState.setValue(current.withFieldErrors(usernameValidation, passwordValidation, null));
            return;
        }

        uiState.setValue(current.withLoading());

        final AuthMode submitMode = current.mode;
        final String submitUsername = current.username;
        final String submitPassword = current.password;

        executor.execute(() -> {
            AuthResult result;
            try {
                if (submitMode == AuthMode.LOGIN) {
                    result = authRepository.login(submitUsername, submitPassword);
                } else {
                    result = authRepository.register(submitUsername, submitPassword);
                }
            } catch (Exception e) {
                result = new AuthResult.Error(
                        "Une erreur inattendue est survenue. Veuillez réessayer.",
                        AuthErrorField.GENERAL
                );
            }

            final AuthResult finalResult = result;
            mainHandler.post(() -> {
                if (finalResult instanceof AuthResult.Success) {
                    uiState.setValue(new AuthUiState());
                } else if (finalResult instanceof AuthResult.Error) {
                    AuthResult.Error err = (AuthResult.Error) finalResult;
                    AuthUiState latest = currentState();
                    uiState.setValue(latest.withFieldErrors(
                            err.field == AuthErrorField.USERNAME ? err.message : null,
                            err.field == AuthErrorField.PASSWORD ? err.message : null,
                            err.field == AuthErrorField.GENERAL ? err.message : null
                    ));
                }
            });
        });
    }

    /**
     * Ferme la session persistée de l'utilisateur connecté et réinitialise le formulaire.
     */
    public void logout() {
        executor.execute(() -> {
            authRepository.logout();
            mainHandler.post(() -> uiState.setValue(new AuthUiState()));
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        executor.shutdownNow();
    }
}
