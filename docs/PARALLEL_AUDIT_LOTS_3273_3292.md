# Groupe 3273–3292 — robustesse de lecture de l'outbox

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Périmètre : `CloudProfilePendingSnapshotStore.kt` et ses tests.

## Constat
Le lecteur de l'enveloppe JSON bornée répétait la lecture en bloc lorsqu'un flux renvoyait zéro octet sans signaler la fin. Pour un flux non standard ou non bloquant, ce comportement pouvait provoquer une boucle sans progression et immobiliser la récupération de la file cloud.

## Correctif
- Le lecteur vérifie désormais la limite puis effectue une lecture unitaire lorsqu'une lecture en bloc ne progresse pas.
- La lecture unitaire compte bien dans la limite totale ; un octet excédentaire entraîne toujours un refus.
- Le décodage UTF-8 reste strict (entrée mal formée ou non représentable rejetée).
- Le paramètre de taille négatif est rejeté immédiatement.

## Non-régression ajoutée
- Première lecture en bloc à zéro puis flux valide : le contenu est lu.
- Première lecture en bloc à zéro puis dépassement de la limite : le contenu est rejeté.

## État
- Code et tests enregistrés sur cette branche.
- Tests non exécutés ; aucun build, lint, compilation, APK ou workflow Actions lancé.
- Aucune donnée utilisateur ni donnée distante touchée.
- `main` reste intacte.
