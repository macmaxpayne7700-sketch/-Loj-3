# Groupe 4773–4792 — audit des préférences globales et de l’isolation des profils

Date : 2026-12-17  
Branche : `android/rebuild-from-main`

## Périmètre
Inventaire des préférences SharedPreferences susceptibles de représenter des données propres à un profil, contrôle de leur migration, et vérification de leur comportement lors des imports ZIP et restaurations cloud.

Fichiers inspectés :
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/ProgressionProfileMigration.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudGameAccountProfilePayload.kt`
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionPlayerProfile.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/GiftCodeRepository.kt`

## Cartographie des données

### Données de profil correctement identifiées
- `player_profiles_v1` : collection des profils et de leurs données de jeu.
- `active_profile_id` : identité du profil actif.
- `progression_profile_<profileId>` et son marqueur de migration : progression Coach isolée par profil.
- Les anciennes clés `goal_power`, `goal_troops`, `goal_resources` et `svs_prep_check_0..4` : données héritées globales, migrées une seule fois vers le profil actif puis supprimées.
- `cloud_alliance_id` dans `lands_of_jail_account_v1` : ancienne association globale migrée vers le profil actif, puis supprimée. Le chemin de restauration ZIP utilise `restored_cloud_alliance_id` comme relais temporaire et rattache l'identifiant au profil actif de l'archive.
- `gorilla_damage_log_v1` : ancienne copie globale concurrente de `SavedPlayerProfile.gorillaRuns`. Le défaut a été détaillé dans le rapport du groupe 4753–4772.

### Données globales cohérentes avec leur usage actuel
- `gift_codes_cache_v1` contient le catalogue partagé des codes cadeaux du jeu, pas les données d'un compte joueur.
- `routine_items_v1` contient les minuteurs/rappels génériques de l'application. Aucun lien par profil n'est défini dans le modèle actuel ; sa portée globale paraît intentionnelle.
- `selectedGorilla`, le mode tactique et la position d'événement sont des états UI en mémoire dans le code examiné, pas des préférences persistées communes aux profils.

## Nouveau défaut confirmé : import d'une ancienne archive et anciennes préférences SvS de destination

Les archives actuelles exportent toujours `localProgressPreferencesJson`, y compris un objet vide. À l'import, `applyLocalProgressPreferences` supprime les anciennes clés de progression présentes sur l'appareil, puis applique le snapshot source. Ce chemin évite de conserver les anciennes valeurs de destination.

Cependant, le champ `localProgressPreferencesJson` est nullable dans `BackupPayload` pour compatibilité avec les archives plus anciennes. Si ce champ est absent/null :
1. l'import ZIP remplace les profils et le profil actif, mais ne purge pas les anciennes clés `goal_*` / `svs_prep_check_*` de l'appareil ;
2. `reloadProfilesAfterBackupRestore` détecte ensuite ces clés historiques ;
3. si le profil actif importé ne contient pas déjà d'objectifs ni de cases SvS cochées, le code les copie depuis les préférences locales de destination dans le profil importé ;
4. les clés sont ensuite supprimées.

Une ancienne sauvegarde qui ne transporte pas ce champ peut donc recevoir les objectifs SvS d'un autre profil ou d'une ancienne installation sur l'appareil de destination. Ce n'est pas une fuite vers un autre compte distant, mais une contamination locale lors de la restauration.

## Autres observations

- La migration initiale des préférences SvS est bornée au profil actif et utilise un marqueur one-shot. Elle n'est pas réappliquée après suppression des clés.
- Le bloc de progression des archives récentes est validé par liste blanche et contrôle de types ; les clés Coach sont vérifiées par identifiant de profil.
- Le relais `restored_cloud_alliance_id` est consommé pendant la migration de restauration, puis retiré. Il reste important que les archives sans identifiant n'héritent pas de l'ancien lien de destination.
- L'historique Gorille demeure le défaut inter-chemins déjà identifié : source globale prioritaire au chargement/export, réécrite à l'import et dans la restauration cloud.

## Corrections requises

1. Pour une archive ancienne sans `localProgressPreferencesJson`, ne jamais importer automatiquement les préférences SvS de destination dans le profil restauré. Considérer le bloc absent comme « aucune donnée source », et non comme autorisation de réutiliser l'état local.
2. Préserver la migration legacy SvS normale au démarrage uniquement lorsqu'aucune restauration/import vient de remplacer les profils, avec un marqueur de provenance explicite si nécessaire.
3. Corriger de façon coordonnée la source Gorille globale selon le rapport 4753–4772.
4. Ajouter des tests de compatibilité pour une ancienne archive sans le champ de progression, avec des clés de destination non vides et un profil source vide ; vérifier également le cas d'une archive récente avec snapshot vide.
5. Conserver routines et catalogue cadeaux globaux tant que leur modèle produit reste générique et partagé ; ne pas les convertir artificiellement en données par profil.

## Décision de ce groupe

Audit et rapport uniquement. Pas de modification Kotlin/SQL publiée : les deux corrections d'import/migration doivent être réalisées avec les changements coordonnés du modèle de sauvegarde et testées sur des archives historiques réelles ou fixtures versionnées.

Aucun test, lint, compilation, build Android, APK ou GitHub Actions lancé, conformément à la consigne d'attendre la fin de tous les groupes. Aucune modification Supabase, SQL, RLS ou donnée distante.

## Suite

Groupe 4793–4812 : auditer la cohérence du modèle `SavedPlayerProfile` avec le payload cloud (champs inclus, champs optionnels, versions anciennes et valeurs par défaut), puis vérifier les migrations de schéma et la compatibilité des archives.
