# Groupe 4733–4752 — audit d'isolation des profils et caches locaux

Date : 2026-12-17  
Branche : `android/rebuild-from-main`  
Nature : audit statique en lecture seule ; aucun correctif appliqué.

## Périmètre

Inspection de `LandsOfJailApp.kt`, `GiftCodeRepository.kt`, `ProfileOwnershipStore.kt`, `CloudProfileSyncStatusStore.kt`, `CloudProfilePendingSnapshotStore.kt`, des files de captures, de l'écran d'historique et des écrans d'alliance/propositions.

## Protections confirmées

1. **File d'analyse des captures** : les entrées sont stockées sous `queue_<profileId>`, avec validation de l'identifiant de profil. Les images mises en attente sont conservées dans le répertoire privé `analysis-captures`; le nettoyage d'orphelins prend le verrou de stockage partagé.
2. **Statut de synchronisation cloud** : clé composite profil + UUID du compte, validation des deux identifiants, et vérification de l'accountId dans le JSON. Les anciennes clés sans suffixe de compte sont migrées seulement si leur propriétaire correspond au compte attendu, puis supprimées.
3. **Snapshots cloud en attente** : fichiers sous `noBackupFilesDir`, noms construits à partir du compte et du profil, contenu vérifié contre ces deux identifiants, génération monotone et verrou interprocessus.
4. **Propriété des profils** : `ProfileOwnershipStore` sépare l'état de propriété des profils et vérifie l'UUID du compte avant autorisation de synchronisation.
5. **Catalogue des codes cadeaux** : cache global `gift_codes_cache_v1`. Il contient un catalogue public de codes du jeu, pas des données personnelles ni des jetons ; le partage entre profils est cohérent.
6. **Routines** : `routine_items_v1` est également global dans `loj_assistant`. Ce sont des minuteries/rappels génériques du jeu, pas une donnée de progression du Coach. L'interface ne présente pas actuellement ce réglage comme propre à chaque profil ; à garder comme décision produit si l'on souhaite un jour des routines différentes par compte de jeu.

## Défaut confirmé — historique Gorille global qui peut écraser les données du profil restauré

Le modèle `SavedPlayerProfile` possède déjà `gorillaRuns`, donc l'historique est inclus dans le profil et dans les archives.

Cependant, le chemin de chargement/restauration du profil actif lit aussi la clé globale `gorilla_damage_log_v1`, puis applique :
`gorillaRuns = restoredGorillaRuns.ifEmpty { active.gorillaRuns }`.

Le chemin d'import ZIP réécrit lui-même cette clé globale depuis l'historique du profil restauré. Mais lors d'un chargement où la clé globale préexistante est non vide, cette valeur globale est prioritaire sur `active.gorillaRuns`. Cela crée un risque de contamination entre profils et peut remplacer l'historique Gorille de l'archive restaurée par celui qui était précédemment actif sur l'appareil.

Le même champ global est également réécrit lors de l'autosauvegarde du profil actif. Le format profil contient donc deux sources concurrentes pour la même donnée : le champ inclus dans chaque profil et une clé globale historique.

**Correction recommandée pour un lot dédié :**
- faire de `SavedPlayerProfile.gorillaRuns` l'unique source de vérité par profil ;
- ne lire `gorilla_damage_log_v1` que dans une migration legacy explicite, limitée au profil actif historique et marquée comme terminée atomiquement ;
- supprimer toute priorité de la clé globale pendant un import ZIP ou une restauration cloud ;
- conserver éventuellement la clé globale en lecture seule le temps de la migration, puis la retirer ;
- ajouter des tests : profil A avec historique non vide / profil B vide, import ZIP de B alors que la clé globale contient A, restauration cloud et migration legacy.

Aucun correctif n'a été appliqué dans ce groupe afin de traiter ensemble l'import ZIP, le chargement initial, la sauvegarde et les migrations, sans créer une nouvelle divergence.

## Autres observations

- Les statuts de notification des propositions sont mémorisés dans des préférences globales à l'installation et indexés par identifiant de proposition. Ils ne contiennent que l'état précédent, pas le contenu du message. Cela peut conserver des marqueurs de lecture entre sessions, mais aucun accès au contenu d'un autre compte n'a été démontré.
- Les photos de propositions en attente restent un risque inter-comptes déjà signalé au groupe 4713–4732 : la clé locale ne mémorise pas le propriétaire UUID.
- Les captures et snapshots cloud sont cloisonnés par profil ou par profil + compte. Aucun mélange inter-comptes n'a été constaté dans ces magasins.

## Conclusion

Le stockage des files de captures et des états cloud est globalement bien cloisonné. Le défaut principal de ce groupe concerne la double source de vérité de l'historique Gorille : une clé globale peut prévaloir sur le champ propre au profil lors du chargement/restauration. Il faut corriger ce point avant la campagne finale de tests.

Aucun fichier applicatif ou SQL modifié ; aucune donnée Supabase touchée. Aucun test, lint, compilation, build, APK ou workflow GitHub Actions exécuté, conformément à la consigne d'attendre la fin de tous les lots.
