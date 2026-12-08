package com.example.data.model;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Entité Room représentant un compte utilisateur local avec mot de passe haché et salé (PBKDF2).
 */
@Entity(
        tableName = "users",
        indices = @Index(value = {"username"}, unique = true)
)
public class User {

    @PrimaryKey(autoGenerate = true)
    public final long id;

    @NonNull
    public final String username;

    @NonNull
    @ColumnInfo(name = "password_hash")
    public final String passwordHash;

    @NonNull
    public final String salt;

    @ColumnInfo(name = "created_at")
    public final long createdAt;

    /**
     * Constructeur complet utilisé par Room.
     */
    public User(
            long id,
            @NonNull String username,
            @NonNull String passwordHash,
            @NonNull String salt,
            long createdAt
    ) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.createdAt = createdAt;
    }

    /**
     * Constructeur utilisé lors de l'inscription d'un nouvel utilisateur.
     */
    @Ignore
    public User(
            @NonNull String username,
            @NonNull String passwordHash,
            @NonNull String salt,
            long createdAt
    ) {
        this(0L, username, passwordHash, salt, createdAt);
    }

    /**
     * Retourne une copie de l'utilisateur avec l'identifiant généré après insertion.
     */
    @NonNull
    public User withId(long insertedId) {
        return new User(insertedId, username, passwordHash, salt, createdAt);
    }
}
