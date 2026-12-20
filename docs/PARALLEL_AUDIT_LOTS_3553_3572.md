# Audit parallèle — lots 3553–3572

## Périmètre
Normalisation des noms d'alliance et de profil affichés dans l'en-tête du tableau de bord Android. Branche `android/rebuild-from-main`.

## Défaut confirmé
Les fonctions `dashboardCoachTitle()` et `dashboardWelcomeLabel()` s'appuyaient sur `trim()` et la classe regex `\\s`. Ces traitements ne couvrent pas de manière uniforme certains espaces Unicode fréquents dans les noms copiés depuis des claviers ou d'autres applications, notamment l'espace insécable (U+00A0). Des noms pouvaient donc conserver des espacements incohérents dans l'en-tête, voire afficher un message de bienvenue composé uniquement d'espaces.

## Correction
- Ajout de `normalizeDashboardSingleLineText()`, qui reconnaît `isWhitespace()` et `isSpaceChar()`.
- Réduction des séquences d'espaces Unicode à un espace ordinaire.
- Suppression des espaces de début et de fin.
- Application commune aux noms d'alliance, au libellé Coach de secours et au nom du profil.
- Les caractères du nom, y compris les caractères non latins, restent inchangés.

## Tests ajoutés
- `normalizesNonBreakingAndIdeographicSpacesInAllianceNames`
- `normalizesNonBreakingAndIdeographicSpacesInProfileNames`

Tests écrits mais non exécutés.

## Commits
- `DashboardCoachTitle.kt` : `4bf60ec19492c1b2d1542e02717b174749fd34f8`
- `DashboardWelcomeLabel.kt` : `c991db4185ac556a3ae8578b4d0209b84cce57ab`
- Test Coach : `b5fb8b4496a512d47fddb29cc86b3f23cb1e81a8`
- Test accueil : `be8b80cd1cf7bedf77708ef4348bb29391da64b6`

## Validation différée
Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucune donnée utilisateur, profil, compte, capture ou donnée Supabase modifiée ou supprimée. `main` et les branches historiques restent intactes.

## À reprendre
La validation finale devra exécuter les tests UI ciblés et contrôler l'affichage réel sur téléphone et tablette avec des noms Unicode longs.
