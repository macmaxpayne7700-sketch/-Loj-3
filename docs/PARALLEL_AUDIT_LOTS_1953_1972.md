# Lots 1953–1972 — fiabilité de la reprise cloud

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Défaut corrigé

La fonction `isRetryableCloudSyncFailure` traitait auparavant toute `IOException` comme transitoire avant d'examiner son message. Une réponse de conflit de révision ou de changement de compte enveloppée dans une `IOException` pouvait donc être réessayée par WorkManager, alors qu'un retry du même snapshot ne résout pas le conflit et n'est pas sûr.

L'ordre est maintenant :
1. Identifier les conflits de révision et les changements de compte ; ils sont terminaux et ne déclenchent pas de retry.
2. Traiter les `IOException` restantes comme erreurs réseau transitoires.
3. Conserver les règles existantes pour HTTP 5xx, timeout et erreurs réseau temporaires.

## Tests ajoutés

- `IOException("HTTP conflict: revision changed")` : non réessayable.
- `IOException("Connection reset")` : réessayable.
- Les assertions existantes pour conflits et changement de compte restent présentes.

Les tests sont écrits mais **non exécutés** conformément à la consigne de différer la validation globale.

## Protection des données

Aucun changement au mécanisme de compare-and-swap, aux contrôles de session/propriété, au stockage local ou aux données Supabase. Aucun profil ou fichier n'a été supprimé ou remplacé.

## Validations différées

Aucun test, build, lint, workflow GitHub Actions ou APK lancé.

## Suite

Poursuivre la conception d'une reprise persistante dédiée au profil actif, en s'assurant qu'une seule voie d'écriture cloud puisse envoyer un snapshot donné et que les générations locales plus récentes ne soient jamais écrasées.
