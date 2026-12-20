# Groupe 2673–2692 — Identité de compte pendant la synchronisation

## Périmètre
Durcissement de l'identité épinglée lors d'une opération cloud multi-profils.

## Défaut corrigé
Le garde-fou comparait les identifiants de compte à l'identique, mais acceptait un identifiant initial ou courant contenant des espaces périphériques ou des caractères de contrôle. Ces valeurs mal formées pouvaient rendre le contexte d'authentification ambigu.

## Changements
- L'identité de départ doit être non vide, sans espaces périphériques et sans caractères de contrôle ASCII.
- La même validation est appliquée à chaque identité active avant de poursuivre le lot.
- La comparaison reste exacte : aucune normalisation silencieuse d'un identifiant n'est effectuée.
- Tests ajoutés pour les espaces périphériques, retours à la ligne et identité active vide.

## Fichiers
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileBatchIdentity.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileBatchIdentityTest.kt`

## Vérification
Tests ajoutés, non exécutés. Aucun build, lint, workflow Actions ou APK lancé. Aucune session, donnée utilisateur ou donnée Supabase modifiée.

## Suivi
Les lots 2673–2692 désignent le groupe de suivi, pas 20 fonctionnalités indépendantes.
