package com.example.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteConstraintException;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import com.example.data.local.DiscoverDao;
import com.example.data.local.DiscoverDatabase;
import com.example.data.model.User;
import com.example.data.model.UserProfile;
import com.example.utils.InputValidator;
import com.example.utils.PasswordHasher;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Gère l'inscription, la connexion sécurisée (PBKDF2WithHmacSHA256) dans Room (SQLite)
 * et la persistance locale de la session utilisateur via SharedPreferences.
 */
public class AuthRepository {

    private static final String PREFS_NAME = "discover_auth_session";
    private static final String KEY_LOGGED_IN_USER_ID = "logged_in_user_id";

    private final SharedPreferences preferences;
    private final DiscoverDao dao;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService initExecutor = Executors.newSingleThreadExecutor();
    private final MediatorLiveData<AuthSessionState> sessionState = new MediatorLiveData<>();

    @Nullable
    private LiveData<User> currentUserSource;

    public AuthRepository(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        this.preferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.dao = DiscoverDatabase.getDatabase(appContext).discoverDao();

        setSessionValueSafely(AuthSessionState.Loading.INSTANCE);

        // Lecture asynchrone initiale de la session sauvegardée
        initExecutor.execute(() -> {
            long savedId = preferences.getLong(KEY_LOGGED_IN_USER_ID, -1L);
            bindUserSource(savedId > 0L ? savedId : null);
        });
    }

    /**
     * Retourne le flux LiveData indiquant si un utilisateur possède une session persistée active.
     */
    @NonNull
    public LiveData<AuthSessionState> getSessionState() {
        return sessionState;
    }

    /**
     * Crée un nouveau compte utilisateur avec mot de passe haché et salé (PBKDF2),
     * persiste la session et synchronise le nom affiché du profil.
     */
    @WorkerThread
    @NonNull
    public AuthResult register(@NonNull String rawUsername, @NonNull String rawPassword) {
        String usernameError = InputValidator.validateUsername(rawUsername);
        if (usernameError != null) {
            return new AuthResult.Error(usernameError, AuthErrorField.USERNAME);
        }
        String passwordError = InputValidator.validatePassword(rawPassword);
        if (passwordError != null) {
            return new AuthResult.Error(passwordError, AuthErrorField.PASSWORD);
        }

        String cleanUsername = rawUsername.trim();
        if (dao.getUserByUsername(cleanUsername) != null) {
            return new AuthResult.Error(
                    "Ce nom d'utilisateur est déjà utilisé.",
                    AuthErrorField.USERNAME
            );
        }

        PasswordHasher.HashedPassword hashed = PasswordHasher.hashPassword(rawPassword);
        User newUser = new User(
                cleanUsername,
                hashed.hash,
                hashed.salt,
                System.currentTimeMillis()
        );

        try {
            long insertedId = dao.insertUser(newUser);
            User createdUser = newUser.withId(insertedId);
            persistSession(insertedId);
            syncDisplayNameWithUser(cleanUsername);
            bindUserSource(insertedId);
            return new AuthResult.Success(createdUser);
        } catch (SQLiteConstraintException e) {
            return new AuthResult.Error(
                    "Ce nom d'utilisateur est déjà utilisé.",
                    AuthErrorField.USERNAME
            );
        }
    }

    /**
     * Authentifie un utilisateur existant par comparaison en temps constant du hachage salé
     * et ouvre une session persistante.
     */
    @WorkerThread
    @NonNull
    public AuthResult login(@NonNull String rawUsername, @NonNull String rawPassword) {
        String usernameError = InputValidator.validateUsername(rawUsername);
        if (usernameError != null) {
            return new AuthResult.Error(usernameError, AuthErrorField.USERNAME);
        }
        String passwordError = InputValidator.validatePassword(rawPassword);
        if (passwordError != null) {
            return new AuthResult.Error(passwordError, AuthErrorField.PASSWORD);
        }

        String cleanUsername = rawUsername.trim();
        User existingUser = dao.getUserByUsername(cleanUsername);
        if (existingUser == null) {
            return new AuthResult.Error(
                    "Utilisateur introuvable.",
                    AuthErrorField.USERNAME
            );
        }

        boolean matches = PasswordHasher.verifyPassword(
                rawPassword,
                existingUser.passwordHash,
                existingUser.salt
        );
        if (!matches) {
            return new AuthResult.Error(
                    "Mot de passe incorrect.",
                    AuthErrorField.PASSWORD
            );
        }

        persistSession(existingUser.id);
        syncDisplayNameWithUser(existingUser.username);
        bindUserSource(existingUser.id);
        return new AuthResult.Success(existingUser);
    }

    /**
     * Efface la session enregistrée (déconnexion) et bascule vers l'écran d'authentification.
     */
    @WorkerThread
    public void logout() {
        preferences.edit().remove(KEY_LOGGED_IN_USER_ID).commit();
        bindUserSource(null);
    }

    private void persistSession(long userId) {
        preferences.edit().putLong(KEY_LOGGED_IN_USER_ID, userId).commit();
    }

    private void syncDisplayNameWithUser(@NonNull String username) {
        UserProfile existingProfile = dao.getUserProfileSync();
        String topics = existingProfile != null && !existingProfile.preferredTopics.trim().isEmpty()
                ? existingProfile.preferredTopics
                : DiscoverDatabase.DEFAULT_PROFILE_TOPICS_CSV;
        dao.upsertUserProfile(new UserProfile(1L, username, topics));
    }

    private void bindUserSource(@Nullable Long userId) {
        Runnable task = () -> {
            if (currentUserSource != null) {
                sessionState.removeSource(currentUserSource);
                currentUserSource = null;
            }
            if (userId == null || userId <= 0L) {
                sessionState.setValue(AuthSessionState.Unauthenticated.INSTANCE);
                return;
            }
            currentUserSource = dao.getUserById(userId);
            sessionState.addSource(currentUserSource, user -> {
                if (user != null) {
                    sessionState.setValue(new AuthSessionState.Authenticated(user));
                } else {
                    sessionState.setValue(AuthSessionState.Unauthenticated.INSTANCE);
                }
            });
        };
        if (Looper.myLooper() == Looper.getMainLooper()) {
            task.run();
        } else {
            mainHandler.post(task);
        }
    }

    private void setSessionValueSafely(@NonNull AuthSessionState state) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            sessionState.setValue(state);
        } else {
            sessionState.postValue(state);
        }
    }
}
