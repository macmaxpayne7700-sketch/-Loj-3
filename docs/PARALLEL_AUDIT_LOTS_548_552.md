# Lots 548 à 552 — garde-fous de restauration et stabilité du stockage

Branche : `android/rebuild-from-main`
Base : `c19b6b8745a85eced9f0ec0f5ead10689e4a961e`
Commit test : `b902ffc89e0693a4ba54c03535af5087e6902cdc`

## Lot 548 — interruption de l'import avant lecture de l'archive

**TEST AJOUTÉ — NON EXÉCUTÉ**

Dans `PlayerProfileBackupArchiveTest.kt`, un test prépare une archive ZIP valide, prend une copie de toutes les préférences après l'export, puis simule le garde-fou qui bloque l'import (capture/inbox en attente) via le callback `beforeImport` de `importFromFile`.

Le test vérifie que l'import échoue et que le snapshot complet des préférences, la liste des profils et le profil actif restent strictement identiques. Il ne simule pas un arrêt brutal du processus ni une panne matérielle.

## Lot 549 — verrouillage de l'import et invalidation des autosaves

**AUDITÉ — CODE PRÉSENT, TESTS EXISTANTS**

`importFromFile` prend le verrou exclusif, invalide les générations d'autosave, exécute le garde-fou final sous le verrou, puis effectue l'import. Les générations sont invalidées à nouveau en sortie, y compris en cas d'échec. Les tests existants couvrent la sérialisation des opérations et l'attente des générations/invalidation derrière le verrou.

**À VALIDER :** concurrence Android réelle entre autosave, capture, changement de profil et import ; arrêt du processus pendant les phases de restauration.

## Lot 550 — export et cohérence des données

**AUDITÉ — CODE PRÉSENT**

L'export ZIP prend le même verrou exclusif. Les snapshots profils et progression Coach sont lus dans le parcours protégé ; les images sont copiées par flux bornés, avec synchronisation disque et SHA-256. L'import vérifie les entrées, limites et empreintes avant la publication des références et la mise à jour des préférences.

**À VALIDER :** panne disque, URI SAF révoquée, espace insuffisant et interruption pendant copie/renommage sur appareils réels.

## Lot 551 — nettoyage des archives temporaires

**AUDITÉ — CODE PRÉSENT**

Le nettoyage des ZIP cloud abandonnés est protégé par le verrou et cible uniquement les fichiers réguliers dont le nom correspond au préfixe/suffixe généré dans le répertoire privé canonique `noBackupFilesDir`. Le parcours d'envoi reprend d'abord un checkpoint TUS en attente ; le nettoyage n'est appelé qu'en l'absence de reprise à effectuer.

**À VALIDER :** panne entre création du fichier et écriture du checkpoint, entre finalisation distante et suppression locale, et redémarrage pendant la reprise TUS.

## Lot 552 — validation de transfert sur appareils

**À FAIRE — NON VALIDÉ**

Aucun essai réel téléphone → cloud/ZIP → tablette n'a été exécuté dans cette série. Il reste à comparer les profils, héros, robots, ressources, progression Coach, Alliance, historiques, routines/minuteries et images après restauration. Le téléphone source doit rester intact jusqu'à la vérification complète ; ne pas désinstaller l'application ni vider ses données.

## Bilan de la série

- **FAIT :** un test supplémentaire écrit pour vérifier qu'un garde-fou qui bloque l'import laisse toutes les préférences existantes intactes.
- **AUDITÉ :** verrouillage import/export, invalidation autosave, intégrité ZIP et nettoyage des archives TUS abandonnées.
- **À FAIRE :** tests d'arrêt brutal et pannes I/O, tests Android multi-opérations, transfert physique complet.
- **NON EXÉCUTÉ :** aucun test, lint, build, GitHub Actions ou APK.
- Aucune donnée joueur, capture, archive cloud, clé, secret ou migration Supabase distante modifiée.
- `main` intact ; quota Actions et lots K/N réservés à la validation finale.
