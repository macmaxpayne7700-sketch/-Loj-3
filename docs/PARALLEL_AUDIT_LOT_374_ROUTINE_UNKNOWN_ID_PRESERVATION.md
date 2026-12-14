# Lot 374 — Préservation des identifiants de routine inconnus

## Défaut corrigé

Le décodeur local ignorait silencieusement les éléments dont l'identifiant ne faisait pas partie des routines connues de cette version. Le reste de la liste était chargé puis pouvait être réenregistré, ce qui supprimait définitivement l'entrée inconnue.

Cette politique était incohérente avec la validation des archives de transfert, qui rejette déjà les identifiants inconnus.

## Correction

- Un identifiant de routine absent de la liste prise en charge déclenche maintenant une erreur de validation.
- Le mécanisme de récupération existant place alors le JSON complet dans `routine_items_corrupt_backup_v1`.
- Les routines par défaut restent disponibles, mais la donnée d'origine est conservée et n'est pas réécrite silencieusement.

Cela privilégie la conservation des données lorsqu'une sauvegarde provient d'une version plus récente ou d'une extension non reconnue.

## Régression

`RoutineStateRecoveryTest.unsupportedRoutineIdIsQuarantinedInsteadOfSilentlyDiscarded` vérifie qu'une liste contenant une routine connue et une routine inconnue est intégralement conservée en quarantaine, sans écrasement du JSON d'origine.

## État de validation

- Code, test et documentation enregistrés sur `android/rebuild-from-main`.
- Tests non exécutés ; aucun build, lint, GitHub Actions ou APK lancé.
- `main` et Supabase inchangés.
