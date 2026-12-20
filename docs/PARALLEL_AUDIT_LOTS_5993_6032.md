# Groupe 5993–6032 — audit et correctifs du stockage des routines

Date : 2026-12-17
Dépôt : `macmaxpayne7700-sketch/-Loj-3`
Branche : `android/rebuild-from-main`

## Périmètre

- `ui/ResourcesScreen.kt` : restauration, autosauvegarde, pause/reprise et démarrage des minuteries.
- `ui/LandsOfJailApp.kt` : modèle de routine, encodage/décodage, migration historique et accès SharedPreferences.
- `ui/RoutineStateRecoveryTest.kt` et `ui/ResourcesRoutineFailureTest.kt`.

## Défauts corrigés

### 1. Qualification Android incorrecte

Neuf occurrences de `android.content.android.content.Context.MODE_PRIVATE` étaient présentes dans `LandsOfJailApp.kt`. Cette référence de classe est invalide et pouvait bloquer la compilation de ce fichier. Les neuf occurrences ont été remplacées par `android.content.Context.MODE_PRIVATE`.

Commit : `8f3892ca568ab0872992bb62ef29489e6d8a5c2c`.

### 2. Durée de pause restaurée sans borne

Le décodeur acceptait toute valeur `pausedRemainingMs` positive jusqu'à `Long.MAX_VALUE`, alors que les minuteries de routine sont limitées à 10 080 minutes (7 jours). Une valeur persistée démesurée pouvait donc être acceptée puis utilisée lors de la reprise du minuteur, avec risque de débordement lors du calcul de l'échéance.

Correction :
- ajout de la borne commune `MAX_ROUTINE_DURATION_MILLIS = 10080L * 60_000L` ;
- rejet d'une durée restante de pause supérieure à sept jours dans le décodage courant ;
- même contrôle pendant la migration des anciennes préférences ;
- ces valeurs invalides empruntent le chemin existant de quarantaine plutôt que d'être silencieusement corrigées.

Commits :
- code : `da3d33f1ccfdd40e11ce6cf1d5ca0d73ef691add` ;
- test : `2d57ed95a757c0028fe542641bfc68257b6e1297`.

## Contrôles complémentaires

Les chemins examinés conservent les protections déjà en place : identifiants de routine autorisés et uniques, durées entières entre 1 et 10 080 minutes, distinction entre échéance active et temps restant en pause, migration sous le verrou de sauvegarde/restauration, sauvegarde durable avant remplacement et conservation des valeurs corrompues avant retour aux valeurs par défaut.

Le test de récupération a été étendu pour inclure une durée de pause supérieure à sept jours dans le JSON courant et dans les anciennes préférences.

## Vérification après écriture

- Les neuf références Android incorrectes ont disparu du fichier source.
- Le code relu contient la borne des durées de pause.
- Le test relu contient le cas supérieur à sept jours.
- Les blobs relus sont ceux de la branche de travail.

## Tests et environnement

Les tests ont été ajoutés/modifiés mais **non exécutés**, conformément à la consigne de lancer la campagne globale seulement après tous les lots. Aucun lint, build, compilation, APK ou GitHub Actions lancé. Aucun changement Supabase ou production.

## Suite

Poursuivre avec le groupe 6033–6072 sur un sous-système distinct.
