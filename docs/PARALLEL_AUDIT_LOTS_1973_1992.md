# Rapport parallèle — lots 1973–1992

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Périmètre : persistance des statuts du Worker de synchronisation cloud.

## Défaut constaté
`CloudProfileSyncStatusStore.write()` retourne le résultat booléen de `SharedPreferences.Editor.commit()`. Le Worker ignorait ce résultat pour les transitions `SYNCING` et `SYNCED`. Il pouvait donc envoyer un profil sans avoir durablement enregistré son état de travail, ou terminer avec un succès réseau alors que le statut local « synchronisé » n'avait pas été sauvegardé.

## Modifications
1. Avant l'appel réseau, le Worker exige que l'état `SYNCING` soit durablement écrit. En cas d'échec, il lève une IOException et n'envoie pas le profil.
2. Après succès distant, il exige le commit local de `SYNCED`. Si celui-ci échoue, il retourne un échec plutôt que de revendiquer une synchronisation locale confirmée.
3. En cas d'erreur réseau, le Worker tente toujours d'enregistrer QUEUED, CONFLICT ou ERROR, mais ne remplace pas l'exception initiale si ce commit échoue.
4. Ajout d'un test source-level vérifiant l'ordre des opérations et la gestion du retour booléen.

## Garanties conservées
- Statuts cloisonnés par UUID de compte et identifiant de profil.
- Pas de jetons dans WorkManager.
- Pas d'adoption automatique des profils invités.
- Profil actif toujours exclu du Worker pour éviter une concurrence avec l'autosave Compose.
- Aucun changement de données Supabase, de session, de sauvegarde ou de profil local.

## Validation
- Tests ajoutés mais **non exécutés**.
- Aucun build, lint, APK ou workflow GitHub Actions lancé, conformément au séquencement demandé.
- `main` non modifiée.
