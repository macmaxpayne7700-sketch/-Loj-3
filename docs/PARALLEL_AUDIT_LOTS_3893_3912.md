# Audit parallèle — lots 3893–3912

## Périmètre
Synchronisation cloud des profils Coach, gestion des conflits entre appareils, file d'attente et classification des erreurs.

## Vérifications
- Le worker automatique est épinglé à l'identifiant du compte attendu et s'arrête si la session active ne correspond plus.
- Les profils invités ou non revendiqués ne sont pas synchronisés; le profil actif est traité par le flux de premier plan.
- Le payload de progression Coach est chargé sous verrou de sauvegarde, validé, associé au même identifiant de profil et limité en taille avant l'envoi.
- L'écriture distante utilise une lecture de la révision `updated_at`, puis une mise à jour conditionnée par cette révision. Si un autre appareil a modifié le profil entre-temps, zéro ligne n'est modifiée et l'opération devient un conflit explicite.
- La création initiale utilise `resolution=ignore-duplicates` : une création concurrente n'est pas transformée en écrasement.
- La file locale utilise des générations persistantes, un verrou par compte/profil, un accusé de réception durable avant suppression et refuse de remplacer un snapshot corrompu ou plus récent.
- Les erreurs de conflit sont terminales même lorsqu'elles sont enveloppées dans une IOException; seules les erreurs réseau transitoires connues sont relançables. Une IOException locale générique ne déclenche pas de boucle de retry.

## Renforcement apporté
Ajout de quatre tests de politique du worker :
- conflit compare-and-swap imbriqué dans une IOException : non relançable;
- HTTP 503 imbriqué : relançable;
- IOException locale de snapshot corrompu : non relançable;
- SocketTimeoutException imbriquée : relançable.

## Fichier modifié
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerPolicyTest.kt`

## Résultat
Aucun défaut d'écrasement aveugle n'a été constaté dans le chemin audité : la révision distante est comparée avant écriture et les générations locales empêchent l'accusé de réception d'un snapshot ancien de supprimer un nouveau snapshot. Le lot ajoute une couverture des décisions de retry et de conflit enveloppées.

Tests écrits mais non exécutés conformément à la consigne de différer la validation globale jusqu'à la fin des lots. Aucun test, lint, build, APK ou workflow GitHub Actions lancé.
