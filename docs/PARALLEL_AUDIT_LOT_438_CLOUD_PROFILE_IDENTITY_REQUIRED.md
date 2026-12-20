# Lot 438 — identité de compte obligatoire pour les opérations de profils cloud

Branche : `android/rebuild-from-main`.

## Défaut confirmé

Les méthodes `SupabaseAuthRepository.fetchGameAccountProfiles` et `syncGameAccountProfile` acceptaient auparavant `expectedUserId = null`. Le contrôle d'identité du lot n'était donc qu'une protection facultative : un nouvel appelant pouvait oublier le paramètre et effectuer une lecture ou une écriture sous la session active sans rattacher l'opération au compte qui l'avait initiée.

## Correction

- Le paramètre `expectedUserId` est désormais obligatoire et non nullable sur les deux méthodes.
- Après renouvellement de session, les deux chemins construisent systématiquement `CloudProfileBatchIdentity` et vérifient que l'utilisateur actif est toujours celui qui a initié l'opération.
- Le contrôle n'utilise plus de `?.let` facultatif.
- Le bouton « Actualiser » capture l'identifiant de session avant l'appel, refuse l'opération si aucun compte n'est actif et transmet explicitement cette identité.
- Le chemin UI conserve la propagation des annulations et erreurs fatales au lieu de les convertir en message d'échec ordinaire.
- Le lot d'envoi multi-profils existant conserve son identité initiale pour chaque écriture et pour la lecture finale.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt`

## Validation et limites

- Contrôle statique des signatures et des appels présents dans l'écran de sauvegarde.
- Tests existants de `CloudProfileBatchIdentityTest` couvrent le renouvellement de jeton du même compte, le changement de compte et l'absence d'identité initiale.
- Tests non exécutés ; compilation Kotlin/Compose non exécutée.
- Aucun appel réseau, aucune modification Supabase, aucune donnée cloud ou locale modifiée.
- Aucun build, lint, workflow GitHub Actions ou APK lancé.
- La validation complète des appelants et l'exécution des tests restent à faire dans le lot K.

## Commits

- `1976d45a27b54067a78e58cb1b15859d96370da8` — signatures à identité obligatoire.
- `35a7c7deca362bf01feafccbeba69d1216ef5731` — identité capturée dans l'actualisation UI.
- `edb5baf9ce248cef85415c1388e70f2605b05691` — propagation annulation/erreurs fatales.
- `797eb60918e9fb6c04f27ee992736085a399119e` — contrôle d'identité systématique.

**Statut :** correction de code présente ; tests existants non exécutés ; aucune validation appareil.
