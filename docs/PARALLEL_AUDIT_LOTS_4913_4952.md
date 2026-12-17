# Groupe 4913–4952 — migration de l’historique Gorille vers les profils

## Objectif
Supprimer la double source de vérité entre `SavedPlayerProfile.gorillaRuns` et la préférence globale `gorilla_damage_log_v1`, sans perdre les anciennes données ni réimporter l’historique d’un appareil destinataire.

## Correctifs publiés

### 1. Migration legacy unique au démarrage
Dans `LandsOfJailApp.kt` :
- ajout du marqueur `gorilla_history_profile_migrated_v1`;
- si le marqueur est absent et qu'une collection de profils existe, lecture unique de l'ancien historique global;
- transfert uniquement vers le dernier profil actif connu, et uniquement si son historique intégré est vide;
- écriture du profil migré, du marqueur et suppression de l'ancienne clé dans le même `SharedPreferences.Editor.commit()`;
- si aucun profil n'existe, la migration reste en attente : l'historique global n'est pas détruit.

### 2. Source de vérité profil
- l'initialisation utilise désormais uniquement `initialProfile.gorillaRuns`;
- le rechargement après import ZIP utilise uniquement `active.gorillaRuns`;
- l'autosave et la validation d'analyse/capture ne réécrivent plus la préférence globale;
- les restaurations cloud individuelle et groupée marquent la migration comme terminée et retirent la clé globale dans le même commit que les données restaurées.

### 3. Archives ZIP compatibles
Dans `PlayerProfileBackupArchive.kt` :
- l'export lit l'historique du profil actif, jamais la clé globale de l'appareil;
- l'import d'une archive v1 conserve une compatibilité descendante : si le profil actif de l'archive a un historique vide mais que l'ancien champ global de l'archive est non vide, il est transféré uniquement au profil actif;
- les autres profils ne reçoivent jamais ce champ;
- l'import marque la migration terminée et retire la clé globale du terminal destinataire;
- le rollback restaure également l'ancien marqueur et l'ancienne valeur globale si le commit d'import échoue.

### 4. Cas sans profil
Un point important a été préservé : si l'installation n'a pas encore de profil au démarrage, l'ancien historique n'est pas supprimé. Les autosaves ne marquent donc pas artificiellement la migration comme terminée; au prochain démarrage avec un profil actif, la migration unique peut encore récupérer les anciennes entrées.

## Tests ajoutés
`GorillaHistoryProfileIsolationTest.kt` couvre le câblage :
- migration vers le seul profil actif vide;
- absence de lecture globale au chargement et après ZIP, hors migration unique;
- absence de réécriture de la clé globale par les restaurations/autosaves;
- export fondé sur le profil et import avec fallback historique limité au profil actif, plus rollback.

Tests écrits mais non exécutés, conformément à la consigne d'attendre la fin de tous les groupes avant la campagne globale.

## Vérifications et limites
- Relecture GitHub du code modifié, du test et des blocs de commit/rollback effectuée.
- Recherche des références restantes : la seule lecture applicative de `gorilla_damage_log_v1` est la migration legacy; les autres références sont des suppressions/rollback ou le fallback d'archives v1.
- Aucun test, lint, compilation, build, APK ou GitHub Actions exécuté.
- Aucun changement Supabase, SQL, RLS ou données de production.
- Les archives v1 restent acceptées; aucun changement de version du format ZIP n'a été nécessaire.

## Commits
- Migration et suppression des lecteurs/écrivains globaux : `58e75143368a19d78fb784ea8aa40e5b8bbbd573`
- Compatibilité ZIP et rollback : `13be7dfd932820633248d68f73da56dfa8a4b774`
- Préservation de la migration différée sans profil : `331fced950c21fdb6db4d0346be2a497f5a203d1`
- Tests : `f78290adfe36e7f0b67de17d010dd189a5bdabcf`
