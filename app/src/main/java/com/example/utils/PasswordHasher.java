package com.example.utils;

import android.util.Base64;
import androidx.annotation.NonNull;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Utilitaire cryptographique assurant le hachage salé des mots de passe locaux
 * via {@code PBKDF2WithHmacSHA256} (120 000 itérations, sel aléatoire 16 octets)
 * et une comparaison en temps constant.
 */
public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String FALLBACK_ALGORITHM = "PBKDF2WithHmacSHA1";
    private static final int SALT_BYTES = 16;
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH_BITS = 256;

    private PasswordHasher() {
        // Classe utilitaire non instanciable
    }

    /**
     * Conteneur immuable regroupant l'empreinte dérivée et son sel encodés en Base64.
     */
    public static final class HashedPassword {
        @NonNull
        public final String hash;
        @NonNull
        public final String salt;

        public HashedPassword(@NonNull String hash, @NonNull String salt) {
            this.hash = hash;
            this.salt = salt;
        }
    }

    /**
     * Génère un sel aléatoire cryptographique et calcule le hachage salé du mot de passe.
     */
    @NonNull
    public static HashedPassword hashPassword(@NonNull String password) {
        byte[] saltBytes = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(saltBytes);
        byte[] hashBytes = deriveKey(password, saltBytes);
        return new HashedPassword(
                Base64.encodeToString(hashBytes, Base64.NO_WRAP),
                Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        );
    }

    /**
     * Vérifie un mot de passe saisi face au hachage et au sel enregistrés en base SQLite.
     */
    public static boolean verifyPassword(
            @NonNull String password,
            @NonNull String storedHash,
            @NonNull String storedSalt
    ) {
        try {
            byte[] saltBytes = Base64.decode(storedSalt, Base64.NO_WRAP);
            byte[] expectedBytes = Base64.decode(storedHash, Base64.NO_WRAP);
            byte[] actualBytes = deriveKey(password, saltBytes);
            return MessageDigest.isEqual(expectedBytes, actualBytes);
        } catch (Exception ignored) {
            return false;
        }
    }

    private static byte[] deriveKey(@NonNull String password, @NonNull byte[] saltBytes) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), saltBytes, ITERATIONS, KEY_LENGTH_BITS);
        try {
            try {
                return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
            } catch (NoSuchAlgorithmException fallback) {
                return SecretKeyFactory.getInstance(FALLBACK_ALGORITHM).generateSecret(spec).getEncoded();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Impossible de dériver le mot de passe", e);
        } finally {
            spec.clearPassword();
        }
    }
}
