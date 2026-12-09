# Audit Android — sauvegarde et restauration

Date : 2026-12-09  
Dépôt : macmaxpayne7700-sketch/-Loj-3  
Branche : audit/amelioraciones-android  
Périmètre : Android uniquement. Ne pas modifier main ni la partie web.

## Lot de cinq chantiers

### 1. Export local complet
Constat vérifié dans LandsOfJailApp.kt :
- SharedPreferences `lands_of_jail_account_v1` : alliance_workspace, analyses (plafond 50), heroes, resources, current_power, progression_goal, building_progress, robot_progress, vip_level, pending_background_analyses et cloud_alliance_id.
- SharedPreferences `offline_routine` : minutes_*, duration_*, enabled_*, end_* et paused_* pour les routines.
- Les données d'authentification résident dans `loj_secure_auth_v1` et doivent être exclues de l'archive.
- Les captures locales sont stockées dans `filesDir/background-captures`.

À implémenter : archive ZIP versionnée avec manifeste, snapshot cohérent des préférences, images présentes et empreintes de contrôle. Signaler les images absentes sans supprimer les analyses textuelles.

### 2. Import sûr sur un second appareil
À implémenter : ouverture via Storage Access Framework, validation complète avant écriture, sauvegarde locale de sécurité, restauration atomique ou rollback, et protection contre l'écrasement par une archive vide/incomplète. Les URI d'images doivent être remappées vers les fichiers privés du nouvel appareil.

### 3. Images et historique
Constat vérifié :
- enqueueUrisSequentially copie les URI sélectionnées dans `filesDir/background-captures`.
- ScreenshotAnalysisWorker conserve l'URI reçue dans ScreenshotAnalysis.imageUriString.
- L'historique normal est limité à 50 entrées ; les résultats en attente sont stockés séparément dans pending_background_analyses avec un plafond de 50.
- Les captures déjà locales peuvent être incluses dans l'archive. Les URI externes non accessibles au moment de l'export devront être signalées.

À implémenter : table de correspondance URI source -> chemin ZIP -> URI locale restaurée, déduplication des images et gestion des références manquantes.

### 4. Synchronisation cloud Supabase
Constat vérifié dans le code et le schéma :
- Android écrit dans `player_profiles` avec syncPlayerProfile ; cette méthode est un upload, pas une restauration du profil complet.
- `game_account_profiles` existe avec colonnes user_id, profile_id, profile_name, state (jsonb), updated_at et clé primaire (user_id, profile_id).
- Les politiques RLS SELECT/INSERT/UPDATE/DELETE de game_account_profiles limitent l'accès à auth.uid() = user_id.
- Le code Android actuel ne lit pas cette table pour restaurer le profil.

À implémenter : lecture/écriture du même format versionné que l'archive locale, sous le compte authentifié, sans inclure les jetons d'authentification ni les images binaires dans le JSON. Comparer les dates/versions et ne jamais remplacer silencieusement des données locales plus récentes.

### 5. Tableau de bord et validation Android
Constat vérifié : DashboardScreen actuel conserve l'ancien écran centré sur capture/détection et autorisations. La nouvelle présentation attendue n'est pas présente dans la branche auditée. Ne pas inventer le design : retrouver la spécification déjà validée avant de modifier l'écran.

Tests d'acceptation obligatoires :
- export depuis l'ancien téléphone sans altérer ses données ;
- transfert du ZIP par partage Android, sans PC ni câble USB ;
- import sur tablette avec profil, héros, ressources, puissance, progression, alliance, routines, analyses et images ;
- fermeture/réouverture de l'application sans perte ;
- refus d'un ZIP corrompu, incomplet ou vide ;
- restauration cloud testée séparément, sans écrasement silencieux ;
- compilation/test Android uniquement après les modifications et tests prêts.

## Contraintes de sécurité et de livraison
- Ne jamais inclure les préférences `loj_secure_auth_v1`, jetons ou mots de passe dans la sauvegarde.
- Ne pas supprimer ni réinitialiser les données de l'ancien téléphone.
- Conserver les limites de 50 analyses historiques et 50 analyses en attente.
- Ne pas lancer de build GitHub Actions pour un simple audit ; quota Actions à préserver.
- Ne jamais fusionner vers main dans ce chantier.
- Partie web en pause jusqu'à validation complète d'Android.

## État de ce commit
Audit et documentation uniquement. Aucune donnée utilisateur modifiée, aucune migration Supabase exécutée, aucun APK compilé.