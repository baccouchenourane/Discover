package com.example.data.local;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import com.example.data.model.Episode;
import com.example.data.model.Favorite;
import com.example.data.model.ListeningHistory;
import com.example.data.model.PlaybackProgress;
import com.example.data.model.User;
import com.example.data.model.UserProfile;
import com.example.data.model.VisualResource;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Base de données Room (SQLite) de l'application DISCOVER (version 5).
 * Stocke le catalogue, les visuels synchronisés, les favoris, la progression audio,
 * l'historique d'écoute, le profil utilisateur et les comptes locaux sécurisés.
 */
@Database(
        entities = {
                Episode.class,
                VisualResource.class,
                Favorite.class,
                PlaybackProgress.class,
                ListeningHistory.class,
                UserProfile.class,
                User.class
        },
        version = 5,
        exportSchema = false
)
public abstract class DiscoverDatabase extends RoomDatabase {

    public static final String DEFAULT_PROFILE_NAME = "Nourane Baccouche";
    public static final String DEFAULT_PROFILE_TOPICS_CSV =
            "NASA,Sciences,Histoire,IA,Psychologie,Philosophie";

    private static volatile DiscoverDatabase INSTANCE;
    private static final ExecutorService DATABASE_EXECUTOR = Executors.newSingleThreadExecutor();

    public abstract DiscoverDao discoverDao();

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE episodes ADD COLUMN level TEXT NOT NULL DEFAULT 'Découverte'");
            db.execSQL("ALTER TABLE episodes ADD COLUMN durationMinutes INTEGER NOT NULL DEFAULT 3");
            db.execSQL("ALTER TABLE episodes ADD COLUMN tags TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE visual_resources ADD COLUMN credit TEXT NOT NULL DEFAULT 'Image provisoire'");
            db.execSQL("ALTER TABLE visual_resources ADD COLUMN license TEXT NOT NULL DEFAULT 'N/A'");
            db.execSQL("ALTER TABLE visual_resources ADD COLUMN sourceUrl TEXT NOT NULL DEFAULT ''");
            db.execSQL(
                    "CREATE TABLE IF NOT EXISTS listening_history ("
                            + "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                            + "episode_id INTEGER NOT NULL, "
                            + "last_played_at INTEGER NOT NULL, "
                            + "FOREIGN KEY(episode_id) REFERENCES episodes(id) ON DELETE CASCADE"
                            + ")"
            );
            db.execSQL("CREATE INDEX IF NOT EXISTS index_listening_history_episode_id ON listening_history(episode_id)");
        }
    };

    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE episodes ADD COLUMN source TEXT NOT NULL DEFAULT 'DISCOVER Originals'");
        }
    };

    public static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL(
                    "CREATE TABLE IF NOT EXISTS user_profile ("
                            + "id INTEGER NOT NULL PRIMARY KEY, "
                            + "display_name TEXT NOT NULL, "
                            + "preferred_topics TEXT NOT NULL"
                            + ")"
            );
            db.execSQL(
                    "INSERT OR IGNORE INTO user_profile (id, display_name, preferred_topics) "
                            + "VALUES (1, '" + DEFAULT_PROFILE_NAME + "', '" + DEFAULT_PROFILE_TOPICS_CSV + "')"
            );
        }
    };

    public static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL(
                    "CREATE TABLE IF NOT EXISTS users ("
                            + "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                            + "username TEXT NOT NULL, "
                            + "password_hash TEXT NOT NULL, "
                            + "salt TEXT NOT NULL, "
                            + "created_at INTEGER NOT NULL"
                            + ")"
            );
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_users_username ON users(username)");
        }
    };

    /**
     * Retourne l'instance singleton thread-safe de [DiscoverDatabase].
     */
    @NonNull
    public static DiscoverDatabase getDatabase(@NonNull Context context) {
        if (INSTANCE == null) {
            synchronized (DiscoverDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    DiscoverDatabase.class,
                                    "discover_database"
                            )
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                            .fallbackToDestructiveMigration(true)
                            .addCallback(new Callback() {
                                @Override
                                public void onCreate(@NonNull SupportSQLiteDatabase db) {
                                    super.onCreate(db);
                                    // Peuplement initial du catalogue et du profil par défaut en tâche de fond
                                    DATABASE_EXECUTOR.execute(() -> {
                                        DiscoverDatabase database = INSTANCE;
                                        if (database != null) {
                                            DiscoverDao dao = database.discoverDao();
                                            dao.insertEpisodes(InitialDataSeed.getEpisodes());
                                            dao.insertVisualResources(InitialDataSeed.getVisualResources());
                                            if (dao.getUserProfileSync() == null) {
                                                dao.upsertUserProfile(
                                                        new UserProfile(
                                                                1L,
                                                                DEFAULT_PROFILE_NAME,
                                                                DEFAULT_PROFILE_TOPICS_CSV
                                                        )
                                                );
                                            }
                                        }
                                    });
                                }
                            })
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
