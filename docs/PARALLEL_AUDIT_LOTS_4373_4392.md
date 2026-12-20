# Lots 4373–4392 — restauration ZIP et synchronisation cloud en vol

## Périmètre audité
- Remplacement atomique des profils et données Coach par `PlayerProfileBackupArchive.importFromInputLocked`.
- Retour arrière SharedPreferences et conservation/nettoyage des captures restaurées.
- Statuts cloud liés à `(profileId, accountId)`, notamment `remoteRevision`.
- Worker de synchronisation automatique et sauvegarde cloud manuelle.
- Sérialisation des autosaves par `BackupStorageCoordinator`.

## Constat confirmé
L'archive ZIP ne contient pas la révision cloud, ce qui est correct : une révision acquittée sur un autre appareil ne prouve pas que le contenu importé correspond à la ligne distante.

En revanche, la restauration ne touche pas au fichier de préférences `cloud_profile_sync_status_v1`. Sur le même appareil, les profils importés peuvent donc conserver un ancien `remoteRevision` acquitté pour un contenu antérieur. Le prochain envoi pourra tenter de remplacer la ligne cloud avec ce jeton obsolète. Le CAS distant doit alors normalement détecter une divergence, mais l'état local ne représente plus fidèlement le contenu restauré et le comportement de réconciliation n'est pas explicite.

## Pourquoi aucune invalidation isolée n'a été appliquée
Le worker prend un snapshot local sous `BackupStorageCoordinator.withExclusive`, libère ce verrou, puis effectue l'appel réseau. Le marqueur `SYNCING` est écrit avant l'appel, mais une restauration ZIP ne partage pas de verrou avec l'ensemble de la séquence réseau.

Effacer simplement les statuts après le commit ZIP n'est donc pas suffisant :
- un worker peut avoir déjà lu l'ancien snapshot et l'ancienne révision ;
- l'import peut ensuite effacer le statut ;
- le worker en vol peut encore envoyer son ancien snapshot puis réécrire un statut `SYNCED` avec sa révision.

Effacer les statuts avant l'import n'est pas davantage sûr : un échec du commit ou du rollback pourrait laisser les profils d'origine sans leur révision pourtant valide. Annuler WorkManager sans attendre une fin effective ne garantit pas non plus qu'un appel HTTP déjà engagé soit arrêté.

Pour ne pas introduire une fausse garantie de sécurité, aucun effacement de statut, aucune adoption de révision et aucune modification du chemin de restauration n'ont été faits dans ce groupe.

## Correctif architectural requis
Le chantier doit coordonner l'import et les envois cloud avec une primitive de synchronisation commune qui couvre réellement la frontière critique :
1. le worker doit valider que le snapshot local est toujours celui qu'il s'apprête à envoyer ;
2. une restauration doit empêcher qu'un ancien snapshot déjà préparé atteigne Supabase après le commit de restauration ;
3. l'invalidation des révisions doit être atomique avec le remplacement local, et seulement après que le commit de restauration est garanti ;
4. les statuts des profils restaurés doivent revenir à un état explicite de réconciliation, sans prétendre qu'une archive est déjà acquittée ;
5. les tests doivent couvrir le scénario intercalé « worker préparé → import ZIP → reprise worker », ainsi que l'échec du commit et le rollback.

Le verrou actuel de sauvegarde sérialise les écritures locales mais ne couvre pas l'appel réseau suspendu. Une simple extension de ce verrou autour d'une coroutine suspendue serait incorrecte avec un verrou réentrant lié au thread. La prochaine modification devra utiliser une coordination compatible avec les coroutines ou une génération/lease vérifiée au point d'envoi et protégée contre la course avec l'import.

## Audit des protections existantes
- L'import vérifie manifeste, sommes SHA-256, entrées ZIP, identités des profils et références d'images avant le remplacement local.
- Le remplacement des préférences est groupé et un retour arrière restaure les types d'origine.
- Les captures nouvellement créées sont supprimées en cas d'échec, sauf lorsque l'état durable est incertain.
- Le worker écrit `SYNCING` durablement avant de contacter Supabase.
- Le dépôt compare la révision distante à la dernière révision acquittée, et refuse les divergences au lieu d'écraser aveuglément.
- Les tests existants couvrent déjà plusieurs échecs d'import, rollback et transitions de statut, mais pas l'interleaving worker/import décrit ci-dessus.

## Vérifications
- Sources et tests relus depuis `android/rebuild-from-main`.
- Aucun code modifié dans ce groupe : le correctif nécessite une conception commune worker/import et un test de concurrence, pas une suppression locale de statut.
- Aucun test, lint, compilation, build, APK ou workflow Actions lancé.
- Aucune requête ni mutation Supabase effectuée.
- Comparaison : branche en avance de 2584 commits, en retard de 0.
- SHA de `main` inchangé : `592b02bbe25cf575beaa6bb1983b6cbb95f3465a`.
