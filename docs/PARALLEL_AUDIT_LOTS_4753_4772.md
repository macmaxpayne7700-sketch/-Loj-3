# Groupe 4753–4772 — audit de cohérence de l’historique Gorille

Date : 2026-12-17  
Branche : `android/rebuild-from-main`

## Périmètre
Audit statique du cycle de vie de `SavedPlayerProfile.gorillaRuns` et de l’ancienne préférence globale `gorilla_damage_log_v1` : démarrage, changement de profil, autosauvegarde, export ZIP, import ZIP et restauration cloud.

Fichiers relus :
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/LegacyProfileMigration.kt`
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionPlayerProfile.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/PlayerProfileBackupArchiveTest.kt`

## Défaut confirmé

Deux sources de vérité coexistent :
1. `SavedPlayerProfile.gorillaRuns`, correctement rattachée à chaque profil ;
2. `gorilla_damage_log_v1`, préférence globale de l’installation.

### Chemins observés

- Démarrage dans `LandsOfJailApp` : `initialGorillaLoad` lit la préférence globale. L’état Compose utilise ensuite l’historique du profil seulement s’il est non vide, sinon il retombe sur l’historique global. Un profil vide peut donc hériter des données d’un autre profil.
- Export dans `PlayerProfileBackupArchive.exportToUriLocked` : lit `GORILLA_KEY` et choisit la liste globale si elle est non vide, sinon `activeProfile.gorillaRuns`. L’archive peut ainsi contenir un historique global qui ne correspond pas au profil actif, alors même que chaque profil sérialisé contient déjà son propre `gorillaRuns`.
- Import ZIP : restaure à la fois les profils et `GORILLA_KEY` depuis `payload.gorillaDamageLog`. Le profil restauré peut donc être correctement sérialisé tout en laissant une deuxième copie globale.
- Restauration cloud individuelle : écrit `player_profiles_v1`, `active_profile_id` et la préférence globale Gorille à partir du profil restauré.
- Changement de profil : l’état Compose est remplacé par `target.gorillaRuns`, ce qui est cohérent tant que le chargement initial n’a pas injecté l’ancien historique global.
- Migration historique : `LegacyProfileMigration` peut déjà importer `gorilla_damage_log_v1` depuis l’ancien espace `lands_of_jail_account_v1` dans le profil migré. Cette migration est distincte de la préférence globale actuelle et doit rester non destructive.

## Scénarios de contamination

1. Profil A possède des entrées Gorille ; profil B n’en possède aucune. Si la clé globale contient A, le démarrage de B reprend A.
2. Un ZIP de B est importé sur un appareil où la clé globale contient A. Le payload contient bien les historiques de profil, mais l’état Compose rechargé peut privilégier la clé globale restaurée.
3. Un profil cloud sans historique Gorille est restauré alors que la clé globale avait un historique d’un autre profil ; la préférence globale devient vide ou ancienne source concurrente selon le chemin de restauration, et le chargement ultérieur conserve la priorité problématique.
4. L’export peut recopier l’historique global de A dans le champ historique global de l’archive alors que le profil actif exporté est B.

## Correction requise — à réaliser de manière coordonnée

- Faire de `SavedPlayerProfile.gorillaRuns` l’unique source de vérité courante.
- Réserver `gorilla_damage_log_v1` à une migration historique unique, explicitement marquée, et uniquement lorsque le profil cible et l’origine historique sont établis sans ambiguïté.
- Ne jamais utiliser la préférence globale comme valeur de secours au chargement d’un profil existant.
- L’export doit sérialiser les historiques contenus dans chaque profil ; le champ global d’archive doit être supprimé ou maintenu uniquement pour compatibilité de lecture, sans autorité sur les profils.
- L’import ZIP et la restauration cloud doivent restaurer les profils sans recréer une préférence globale concurrente.
- L’autosauvegarde doit persister le profil complet et ne pas réintroduire la préférence globale.
- Ajouter des tests de non-régression couvrant A non vide / B vide, export du profil B, import ZIP de B sur appareil contenant A, restauration cloud et migration historique one-shot.
- Vérifier les archives anciennes qui contiennent un champ global Gorille : la migration de compatibilité doit être bornée au profil actif de l’archive, sans écraser un historique déjà présent dans ce profil.

## Décision de ce groupe

Audit et rapport uniquement. Aucun correctif partiel n’a été publié, car le changement doit couvrir ensemble tous les chemins de lecture/écriture et la compatibilité des anciennes archives.

Aucun test, lint, compilation, build Android, APK ou GitHub Actions n’a été lancé, conformément à la consigne d’attendre la fin de tous les groupes.

Aucune modification Supabase, SQL, RLS ou donnée distante.

## Suite

Groupe 4773–4792 : inventorier les autres préférences globales qui devraient être rattachées à un profil, puis établir une matrice source de vérité / migration / export / import / cloud avant les corrections coordonnées.
