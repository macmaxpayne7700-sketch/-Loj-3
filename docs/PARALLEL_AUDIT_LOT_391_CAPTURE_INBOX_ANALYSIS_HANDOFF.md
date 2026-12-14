# Lot 391 — transfert inbox des captures vers la file d’analyse

Date : 2026-12-14  
Branche : `android/rebuild-from-main`  
Base contrôlée : `09a3c95a377ce7b9a53496d82d301aee19dd41d8`

## Périmètre inspecté

- `GameForegroundMonitorService.kt` : ajout durable des URI à l’inbox par profil.
- `CaptureInboxValueParser.kt` : lecture stricte des URI persistées.
- `ScreenCaptureConsentActivity.kt` : propriété et suppression contrôlée des fichiers sources.
- `LandsOfJailApp.kt` : reprise de l’inbox, staging dans `analysis-captures`, persistance de la file et changement de profil.

## Résultats vérifiés

1. **Inbox avant publication mémoire.** Le service écrit le JPEG privé, synchronise le fichier, puis ajoute son URI à la liste du profil avec `commit()`. Le payload StateFlow n’est publié qu’après cette validation. Si la publication échoue après le commit, la source reste récupérable depuis l’inbox.
2. **Profil d’origine conservé.** Le service inscrit la capture sous `pending_screen_captures_<profileId>` et publie le même `profileId`. L’effet de reprise ne traite le payload que si son profil correspond au profil actif. Une capture d’un autre profil reste dans son inbox.
3. **Changement de profil bloqué pendant le staging.** `pendingQueueStaging` est incrémenté avant le lancement de la coroutine. Le changement de profil, la création de profil et les restaurations cloud/ZIP vérifient les états de staging/traitement ou les captures en attente avant de modifier le profil actif.
4. **Copie durable avant retrait de l’inbox.** Le JPEG source est copié dans `analysis-captures`, puis la file du profil est persistée par `commit()`. Le code relit ensuite la file persistée et vérifie `sourceUriString` avant d’effacer l’URI de l’inbox.
5. **Fenêtre de crash entre file et inbox couverte.** Si le processus s’arrête après le commit de la file mais avant l’effacement de l’inbox, la reprise retrouve la même `sourceUriString`, ne recopie pas la source et termine le retrait du marqueur.
6. **Effacement concurrent protégé.** Le read-modify-write de l’inbox relit la dernière valeur sous `BackupStorageCoordinator.withExclusive`, afin de préserver les captures ajoutées entre-temps par le service.
7. **Source supprimée en dernier.** Le fichier source de `captures` n’est supprimé qu’après le commit qui retire son URI de l’inbox. La suppression est limitée au répertoire privé canonique.

## Doublons et reprise

- Les URI d’un lot sont dédupliquées avec `distinct()`.
- Une source déjà présente dans la file est filtrée par `sourceUriString`.
- Une file récupérée remet les éléments `analyzing` en `waiting`, afin de reprendre après arrêt du processus.
- Les entrées invalides sont mises en quarantaine avant que la file récupérable soit réécrite.

## Conclusion

Aucun défaut certain de perte ou de mélange entre profils n’a été démontré dans ce parcours statique. La fenêtre « file persistée / inbox pas encore nettoyée » est idempotente grâce à `sourceUriString` et à la vérification de la file relue sur disque.

Aucune modification Kotlin n’est justifiée par cet audit. Les points restant à valider relèvent des essais réels sur appareils : arrêt forcé aux différentes frontières de commit, bascule de profil pendant la demande système MediaProjection, stockage presque plein et échec de suppression du fichier source. Ces essais appartiennent au groupe K ; aucun test n’a été exécuté ici.

## Impact et limites

- Aucun code applicatif modifié.
- Aucun test, lint, build Gradle, workflow GitHub Actions ou APK lancé.
- Aucune donnée utilisateur modifiée.
- Aucune intervention Supabase.
- La branche `main` n’a pas été modifiée.
