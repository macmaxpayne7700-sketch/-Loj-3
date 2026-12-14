# Lot 394 — restauration, migration et stabilité de profil pendant les sauvegardes

Date : 2026-12-14  
Branche : `android/rebuild-from-main`  
Base auditée : `d2c8034b0dfea19410076c3091cfeb85ddf4e927`

## Vérifications

- L'import ZIP restaure les URI d'images depuis les entrées d'archive validées et réassocie les images aux analyses du profil.
- La restauration de profil cloud ignore les URI fournies par le cloud et ne réassocie que les URI locales d'une analyse portant le même identifiant.
- La migration historique conserve les préférences sources et utilise un marqueur empêchant la fusion des anciennes données locales de la tablette après restauration ZIP.
- Les données Coach migrées sont checkpointées par profil ; les marqueurs invalides bloquent la fusion plutôt que d'autoriser la réimportation.
- Le changement de profil sauvegarde un snapshot de l'ancien profil et invalide les autosaves en attente.
- Les files de captures et inbox sont indexées par profil ; le changement de profil est bloqué si une capture est en cours, en attente ou en révision.

## Défaut corrigé

Le changement de profil ne vérifiait pas explicitement les états de sauvegarde/restauration ZIP et d'adoption. Un utilisateur pouvait donc changer de profil pendant un export : le profil courant modifié pouvait encore exister uniquement dans l'état Compose, alors que l'export lisait les préférences persistées.

Correction dans `LandsOfJailApp.kt` :

- `switchGameProfile` refuse maintenant le changement pendant export, import, pause des autosaves, verrou d'export ou adoption.
- La création d'un profil applique les mêmes gardes.
- Les gardes bloquent aussi les éléments de file en attente/en analyse, en complément des verrous de capture déjà présents.
- Aucun profil, historique ou fichier image n'est supprimé.

Commit correctif : `1e902cda76dc7524f8d9c5b59c969a4638bbe150`.

## Limites / validations restantes

- Les scénarios réels téléphone → tablette, interruption pendant import et reprise après redémarrage restent à exécuter sur appareils.
- Les tests existants de migration et d'archive n'ont pas été lancés.
- Aucun test, lint, build Gradle, workflow Actions ou APK lancé dans ce lot.
- Aucune donnée utilisateur modifiée et aucune intervention Supabase.

## Statut

Le risque identifié de changement/création de profil pendant une opération de sauvegarde/restauration est corrigé dans la branche de travail. `main` reste inchangée.
