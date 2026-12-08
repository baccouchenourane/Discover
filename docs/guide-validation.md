# Guide de validation universitaire — DISCOVER

Ce document présente le scénario de démonstration pas à pas, la cartographie des fonctionnalités dans le code source ainsi que les emplacements exacts où sont gérées la validation des saisies invalides, l'authentification locale et la persistance SQLite (Room).

---

## 1. Compatibilité Android Studio (poste standard)

- **Gradle Wrapper inclus** : `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` et `gradle/wrapper/gradle-wrapper.properties` (Gradle 9.3.1).
- **Signature debug conditionnelle** (`app/build.gradle.kts`) : la configuration `debugConfig` n'est appliquée que si `debug.keystore` existe à la racine du projet. En son absence, Android Studio utilise automatiquement le keystore debug standard (`~/.android/debug.keystore`), permettant à `./gradlew assembleDebug` de réussir directement après téléchargement.
- **Configuration Firebase & IA (`Firebase AI Logic`)** :
  - `app/google-services.json` est ignoré dans `.gitignore` pour ne jamais exposer d'identifiants dans Git ; un modèle `app/google-services.json.example` est fourni.
  - `MissingGoogleServicesStrategy.WARN` (`app/build.gradle.kts`) et `googleServices.missing.passthrough=true` (`gradle.properties`) garantissent que le projet compile et démarre même sans `google-services.json`.
  - Sur poste local Android Studio, suivre la section **`Configurer l'IA en local`** du `README.md` (placer `app/google-services.json`, enregistrer le SHA-1 et le jeton debug App Check affiché dans Logcat sous le tag `AppCheck`).

---

## 2. Scénario de démonstration étape par étape

1. **Authentification locale (création de compte, validation & connexion)**
   - Au premier lancement (aucune session active), l'écran `AuthScreen` s'affiche dans le thème sombre DISCOVER.
   - Basculer sur l'onglet **Créer un compte** puis tester des saisies invalides (champ vide, nom < 3 caractères, mot de passe < 6 caractères) : des messages d'erreur clairs en français s'affichent sous les champs sans aucun plantage.
   - Créer un compte valide (ex. `nourane` / `discover2026`), ou basculer sur **Se connecter** pour tester un utilisateur inconnu (*« Utilisateur introuvable. »*) ou un mauvais mot de passe (*« Mot de passe incorrect. »*) et le bouton afficher/masquer le mot de passe.
   - Une fois connecté, l'application ouvre directement l'écran d'accueil avec le prénom/nom de l'utilisateur connecté (`Bonjour ...`).

2. **Persistance de session (style Spotify) après fermeture**
   - Fermer complètement l'application (la retirer des applications récentes) puis la **rouvrir** :
     - grâce au jeton de session enregistré dans DataStore (`discover_auth_session`), l'application ouvre **directement** l'écran d'accueil sans redemander de connexion.
   - Dans l'onglet **Profil**, vérifier la présence du badge `@nom_utilisateur` et du bouton **Se déconnecter** ; cliquer dessus pour fermer la session et revenir à `AuthScreen`.

3. **Écran d'accueil (`Découvrir`)**
   - Vérifier que le catalogue initial (6 épisodes dont les 2 épisodes **NASA**) est peuplé automatiquement dans Room (`discover_database`).
   - Vérifier la section **Recommandé pour vous** : affichage de la carte mise en avant `#1 Pour vous`, du bandeau de reprise rapide (si une écoute est en cours) et du bouton **Voir tout >**.
   - Cliquer sur le filtre **NASA** puis sur **Toutes** pour démontrer le filtrage instantané par catégorie.

4. **Recherche & gestion des résultats vides (`Explorer`)**
   - Ouvrir l'onglet **Explorer** dans la barre inférieure.
   - Saisir `Voyager` ou `Euclid` : seuls les épisodes correspondants apparaissent.
   - Saisir une requête inexistante (ex. `xyz123`) : l'écran affiche proprement l'état vide *« Aucun récit ne correspond à votre recherche »* sans erreur ni plantage, puis effacer via l'icône `X`.

5. **Fiche détaillée & Galerie visuelle**
   - Ouvrir l'épisode **Welcome to the Dark Side** (catégorie **NASA**).
   - Montrer la fiche : source, durée, niveau, tags, chronologie complète des 8 visuels documentés avec horodatages.
   - Ouvrir **Galerie**, filtrer par type (*Document*, *Image*, *Illustration*), puis toucher un visuel pour ouvrir la fiche d'inspection détaillée (`VisualInspectionDialog`) et utiliser **Aller à ce moment** pour lancer le lecteur directement à cet horodatage.

6. **Lecteur audio-visuel immersif**
   - Lancer la lecture : observer la synchronisation automatique des visuels par section (pour *Welcome to the Dark Side*, les 8 visuels tirés du PDF s'enchaînent selon le temps écoulé), le mouvement Ken Burns, la palette dynamique extraite de l'image, le spectre vocal animé et les sous-titres **karaoké** synchronisés.
   - Basculer en **Mode immersion** (plein écran) puis revenir à l'écran normal avec le bouton retour.
   - Tester la vitesse de lecture (`1.0x`, `1.25x`, `1.5x`) et le bouton de synthèse vocale (TTS).

7. **Assistant IA contextuel (« Demander à l'IA ») & gestion des erreurs**
   - Depuis le lecteur ou la fiche d'épisode, toucher **Demander à l'IA**.
   - Envoyer une question vide : un message d'erreur clair s'affiche sous le champ sans crash.
   - Couper le réseau (mode avion) puis envoyer une question : l'application affiche un message français explicite (*« Aucune connexion réseau détectée... »*) avec un bouton **Réessayer**.
   - Rétablir le réseau (avec `app/google-services.json` et App Check configurés) et poser plusieurs questions successives sur l'épisode : la session `Chat` est réutilisée pour conserver le fil de la conversation avec un délai maximal de 60 s (`gemini-3.8-flash`). En cas d'erreur 403 App Check, de timeout ou de réponse vide, un message explicite guide l'utilisateur sans plantage.

8. **Bibliothèque (`Ma bibliothèque`), Profil & persistance SQLite**
   - Mettre un épisode en **favori** (icône signet) et avancer la lecture dans le lecteur puis mettre en pause.
   - Ouvrir **Ma bibliothèque** : vérifier la présence de l'épisode dans **Favoris** et dans **Historique**.
   - Ouvrir **Profil**, toucher **Modifier le profil**, tester des saisies invalides (`A`, `12345`, `Test@!`), puis enregistrer un nom valide et ajuster **Mes préférences**.
   - Fermer complètement et rouvrir l'application : le compte connecté, le nom affiché, les préférences, les favoris, l'historique et la position de lecture exacte sont retrouvés à l'identique.

---

## 3. Cartographie des fonctionnalités

| Fonctionnalité | Description | Fichier(s) d'implémentation |
| --- | --- | --- |
| Point d'entrée & routage session | `MainActivity`, observation de `AuthSessionState`, navigation 4 onglets, sauvegarde `onStop()` | `app/src/main/java/com/example/MainActivity.kt` |
| Authentification locale | Écran connexion/inscription style Spotify, `AuthViewModel`, hachage `PBKDF2WithHmacSHA256` + sel aléatoire | `app/src/main/java/com/example/ui/auth/AuthScreen.kt`<br>`app/src/main/java/com/example/ui/auth/AuthViewModel.kt`<br>`app/src/main/java/com/example/data/repository/AuthRepository.kt`<br>`app/src/main/java/com/example/utils/PasswordHasher.kt` |
| Logique métier & états | `DiscoverViewModel` (flux Room, filtres, lecture, chat IA, recommandations) | `app/src/main/java/com/example/ui/DiscoverViewModel.kt` |
| Accueil (`Découvrir`) | Salutation utilisateur connecté, reprise rapide, recommandations IA `#1`, filtres, recherche | `app/src/main/java/com/example/ui/home/HomeScreen.kt`<br>`app/src/main/java/com/example/ui/welcome/WelcomeHeader.kt` |
| Catalogue (`Explorer`) | Recherche par mots-clés, filtres par catégorie (incl. **NASA**) | `app/src/main/java/com/example/ui/explore/CatalogScreen.kt` |
| Fiche épisode & timeline | Métadonnées, liste chronologique des visuels, accès lecteur/galerie/IA | `app/src/main/java/com/example/ui/explore/EpisodeDetailScreen.kt` |
| Galerie & inspection | Grille mosaïque filtrable + dialogue source/crédit/horodatage | `app/src/main/java/com/example/ui/explore/GalleryScreen.kt`<br>`app/src/main/java/com/example/ui/player/VisualInspectionDialog.kt` |
| Lecteur audio-visuel | Lecture `MediaPlayer`, TTS, Ken Burns, palette dynamique, karaoké, mode immersion | `app/src/main/java/com/example/ui/player/AudioPlaybackManager.kt`<br>`app/src/main/java/com/example/ui/player/PlayerScreen.kt` |
| Assistant IA & App Check | Session `Chat` réutilisée (`gemini-3.8-flash`), timeout 60 s, jeton debug Logcat `AppCheck` | `app/src/main/java/com/example/utils/EpisodeAiService.kt`<br>`app/src/main/java/com/example/utils/AppCheckHelper.kt`<br>`app/src/main/java/com/example/ui/player/EpisodeAiChatSheet.kt` |
| Bibliothèque (`Favoris` / `Historique`) | Onglets Favoris & Historique / En cours d'écoute | `app/src/main/java/com/example/ui/library/CollectionScreen.kt` |
| Profil & déconnexion | Nom connecté (`@username`), édition du nom, thèmes favoris, badges, paramètres & bouton **Se déconnecter** | `app/src/main/java/com/example/ui/profile/ProfileScreen.kt` |
| Base de données Room (SQLite) | Schéma v5, migration `MIGRATION_4_5` (`users`), DAO et peuplement initial | `app/src/main/java/com/example/data/local/DiscoverDatabase.kt`<br>`app/src/main/java/com/example/data/local/DiscoverDao.kt`<br>`app/src/main/java/com/example/data/model/User.kt`<br>`app/src/main/java/com/example/data/local/InitialDataSeed.kt`<br>`app/src/main/java/com/example/data/local/EpisodeTranscriptSeed.kt` |
| Repositories | Accès données Room, session/auth et cache recommandations 24 h | `app/src/main/java/com/example/data/repository/DiscoverRepository.kt`<br>`app/src/main/java/com/example/data/repository/UserPreferencesRepository.kt`<br>`app/src/main/java/com/example/data/repository/AuthRepository.kt` |

---

## 4. Gestion des saisies invalides

Toutes les validations sont centralisées dans `app/src/main/java/com/example/utils/InputValidator.kt` et reliées à l'interface :

1. **Authentification (`AuthScreen` / `AuthRepository`)** :
   - Nom d'utilisateur (`InputValidator.validateUsername`) : refus des chaînes vides, < 3 caractères, > 30 caractères ou avec symboles interdits.
   - Mot de passe (`InputValidator.validatePassword`) : refus des mots de passe vides/blancs, < 6 caractères ou > 64 caractères.
   - Erreurs métier (`AuthRepository.register` / `login`) : *« Ce nom d'utilisateur est déjà utilisé. »*, *« Utilisateur introuvable. »*, *« Mot de passe incorrect. »* affichés directement sous le champ concerné (`AuthScreen.kt`).

2. **Profil utilisateur — Nom affiché invalide ou vide** :
   - Règles (`InputValidator.validateProfileName`) : refus des chaînes vides, < 2 caractères, > 40 caractères, ne commençant pas par une lettre ou contenant des symboles spéciaux (regex `^[\p{L}][\p{L}\p{N}\s'\-.]*$`).
   - Interface (`ProfileScreen.kt`) : `isError = true`, message explicite dans `supportingText`, bouton **Enregistrer** désactivé.

3. **Assistant IA — Question vide ou excessive** :
   - Règles (`InputValidator.validateChatQuestion`) : refus des questions vides ou dépassant 500 caractères (`EpisodeAiChatSheet.kt` + `DiscoverViewModel.sendChatMessage`).

4. **Recherche sans résultat & espaces superflus** :
   - Normalisation (`InputValidator.normalizeSearchQuery`) et états vides sans plantage dans `HomeScreen.kt` et `CatalogScreen.kt`.

5. **Absence de réseau & erreurs Firebase / App Check (403 / timeout / vide)** :
   - Vérification préalable via `ConnectivityManager` (`InputValidator.isNetworkAvailable`).
   - `DiscoverViewModel.formatAiError` traduit en français clair l'absence de réseau, l'expiration du délai de 60 s (`TimeoutCancellationException` / `SocketTimeoutException`), l'erreur `HTTP 403` (App Check ou projet Firebase non configuré) et les réponses vides, sans jamais fermer l'application.

---

## 5. Persistance des données (Room / SQLite & DataStore)

Toutes les données utilisateur sont stockées dans la base SQLite locale `discover_database` (`DiscoverDatabase`, version 5 avec migration `MIGRATION_4_5` non destructive) et survivront à la fermeture complète et à la réouverture de l'application :

| Donnée persistée | Table Room (`@Entity`) / Store | DAO / Repository | Moment de sauvegarde |
| --- | --- | --- | --- |
| **Comptes utilisateurs** | `users` (`User.kt` : `username` unique, `password_hash` PBKDF2, `salt` aléatoire) | `DiscoverDao.insertUser` / `getUserByUsername` via `AuthRepository` | À la création d'un compte (`register`) |
| **Session active** | DataStore `discover_auth_session` (`logged_in_user_id`) | `AuthRepository.persistSession` / `logout` | À la connexion/inscription et supprimée sur **Se déconnecter** |
| **Favoris** | `favorites` (`Favorite.kt`) | `DiscoverDao.addFavorite` / `removeFavorite` via `DiscoverRepository.toggleFavorite` | Instantanément au clic sur le signet |
| **Historique d'écoute** | `listening_history` (`ListeningHistory.kt`) | `DiscoverDao.upsertListeningHistory` via `DiscoverRepository.recordListening` | Au lancement ou saut sur un épisode |
| **Position de lecture** | `playback_progress` (`PlaybackProgress.kt`) | `DiscoverDao.saveProgress` via `AudioPlaybackManager.saveCurrentProgress` | À la pause, lors d'un seek et dans `MainActivity.onStop()` |
| **Profil utilisateur** | `user_profile` (`UserProfile.kt`, `display_name`) | `DiscoverDao.upsertUserProfile` via `UserPreferencesRepository` / `AuthRepository` | À l'authentification et à l'édition du profil |
| **Préférences de thèmes** | `user_profile` (`UserProfile.kt`, `preferred_topics`) | `DiscoverDao.upsertUserProfile` via `UserPreferencesRepository.toggleTopic` | À chaque sélection d'un thème favori |

> *Note complémentaire :* Le cache technique des recommandations IA générées (valable 24 heures) est stocké dans DataStore (`UserPreferencesRepository.saveCachedRecommendations`) afin d'éviter des appels réseau redondants à chaque démarrage.
