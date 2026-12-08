package com.example.utils;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.BuildConfig;
import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory;

/**
 * Initialise Firebase App Check avec le fournisseur Debug ou reCAPTCHA selon le type de build.
 *
 * <p>En mode debug :
 * <ul>
 *     <li>Si un jeton {@code FIREBASE_APPCHECK_DEBUG_TOKEN} est transmis par l'Intent, il est
 *     persisté de manière synchrone avant l'installation de {@code DebugAppCheckProviderFactory}.</li>
 *     <li>Sinon, {@code DebugAppCheckProviderFactory} est installé et le jeton généré est
 *     affiché dans Logcat sous le tag {@code "AppCheck"}.</li>
 * </ul>
 * L'appel est protégé par {@code try/catch} afin que l'application démarre même sans
 * fichier {@code app/google-services.json}.
 */
public final class AppCheckHelper {

    private static final String TAG = "AppCheckInit";
    private static final String LOGCAT_APPCHECK_TAG = "AppCheck";

    private static final String DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN";
    private static final String DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store.";
    private static final String DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET";
    private static final String RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key";

    private AppCheckHelper() {
        // Classe utilitaire non instanciable
    }

    /**
     * Configure Firebase App Check pour le contexte et l'Intent donnés.
     */
    public static void configureAppCheck(@NonNull Context context, @Nullable Intent intent) {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context);
            }

            if (BuildConfig.DEBUG) {
                String persistenceKey = FirebaseApp.getInstance().getPersistenceKey();
                SharedPreferences prefs = context.getSharedPreferences(
                        DEBUG_STORE_PREFIX + persistenceKey,
                        Context.MODE_PRIVATE
                );
                String debugToken = intent != null ? intent.getStringExtra(DEBUG_TOKEN_EXTRA) : null;
                FirebaseAppCheck appCheck = FirebaseAppCheck.getInstance();

                if (debugToken != null && !debugToken.isEmpty()) {
                    // Écriture synchrone (.commit) requise avant l'initialisation du fournisseur debug
                    prefs.edit()
                            .putString(DEBUG_SECRET_KEY, debugToken)
                            .commit();
                    appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance());
                    Log.d(TAG, "Jeton debug App Check configuré depuis l'Intent.");
                } else {
                    appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance());
                    String storedSecret = prefs.getString(DEBUG_SECRET_KEY, null);
                    if (storedSecret != null && !storedSecret.trim().isEmpty()) {
                        Log.i(
                                LOGCAT_APPCHECK_TAG,
                                "Jeton debug App Check à enregistrer dans la console Firebase : "
                                        + storedSecret
                        );
                    } else {
                        // Déclenche la génération du secret debug si absent puis l'affiche sous le tag "AppCheck"
                        appCheck.getAppCheckToken(false).addOnCompleteListener(task -> {
                            String generatedSecret = prefs.getString(DEBUG_SECRET_KEY, null);
                            if (generatedSecret != null && !generatedSecret.trim().isEmpty()) {
                                Log.i(
                                        LOGCAT_APPCHECK_TAG,
                                        "Jeton debug App Check à enregistrer dans la console Firebase : "
                                                + generatedSecret
                                );
                            } else {
                                Log.i(
                                        LOGCAT_APPCHECK_TAG,
                                        "DebugAppCheckProviderFactory actif. Consultez Logcat (DebugAppCheckProvider) pour copier le jeton debug."
                                );
                            }
                        });
                    }
                }
            } else {
                int resId = context.getResources().getIdentifier(
                        RECAPTCHA_SITE_KEY_RES,
                        "string",
                        context.getPackageName()
                );
                if (resId != 0) {
                    String siteKey = context.getString(resId);
                    if (!siteKey.trim().isEmpty()) {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        );
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installé.");
                    } else {
                        Log.e(TAG, "La ressource recaptcha_site_key est vide.");
                    }
                } else {
                    Log.e(TAG, "Ressource recaptcha_site_key introuvable dans le package.");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Échec de l'initialisation Firebase App Check (mode repli local conservé)", e);
        }
    }
}
