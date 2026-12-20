# Lots 613 à 617 — identité de session pendant la lecture cloud et garde-fous de restauration

Branche : `android/rebuild-from-main`

## Lot 613 — pagination de l'historique cloud

**CORRIGÉ — commit de code**

La lecture de l'historique Storage vérifie désormais que l'identité locale correspond toujours au compte qui a démarré la lecture :
- avant chaque page ;
- après réception de chaque réponse HTTP ;
- avant de restituer la liste complète.

Une déconnexion ou un changement de compte pendant la pagination fait échouer la lecture. Elle ne renvoie plus une liste qui n'est plus cohérente avec la session courante.

## Lot 614 — couverture de l'identité de session

**COUVERT PAR TEST EXISTANT — NON EXÉCUTÉ**

`CloudArchiveSessionIdentityTest` couvre déjà l'identité identique, le changement de compte, la session absente et l'identité initiale vide. Ce lot réutilise le helper testé dans le nouveau contrôle de pagination ; aucun test redondant n'a été ajouté.

## Lot 615 — import cloud sous verrou

**AUDITÉ — PROTECTION PRÉSENTE**

`PlayerProfileBackupArchive.importFromFile` vérifie le fichier temporaire privé et sa taille, acquiert `BackupStorageCoordinator.withExclusive`, invalide les autosaves en attente et exécute la garde finale de capture/queue avant de lire l'archive et de remplacer les données.

## Lot 616 — intégrité et retour arrière ZIP

**AUDITÉ — TESTS EXISTANTS, NON EXÉCUTÉS**

Les tests de `PlayerProfileBackupArchiveTest` couvrent notamment le rejet d'une archive invalide sans remplacement des profils, la conservation de données lors d'un échec de garde d'import, et la restauration des progressions Coach multi-profils. Les tests ne sont pas exécutés dans cette série.

## Lot 617 — validation réelle du transfert

**À FAIRE — BLOQUANT AVANT VALIDATION FINALE**

Essais requis sur les deux appareils : changement de compte pendant la pagination, coupure réseau pendant TUS, arrêt forcé après finalisation Storage, reprise après reconnexion et restauration ZIP complète avec comparaison des profils, progressions, routines, Alliance et captures référencées. Le transfert téléphone → tablette n'est pas déclaré validé.

## Exécution et sécurité

- Tests, lint, build, GitHub Actions et APK : non exécutés.
- Aucune donnée joueur, archive cloud, capture, secret ou migration Supabase distante modifiés.
- `main` non modifiée.
- Quota Actions et lots K/N réservés.
