# Lots 458 à 462 — identité de capture et coordination du nettoyage

Branche : `android/rebuild-from-main`
Base : commit `4fc4ad069c495224a1f45a396585ae930559a9fe`
Portée : correction ciblée du routage de capture et coordination des opérations de file OCR avec le nettoyage des fichiers orphelins.

## Lot 458 — Profil d'origine obligatoire pour MediaProjection

**CORRIGÉ**
- Suppression du fallback silencieux vers `profile-main` lorsque `EXTRA_CAPTURE_PROFILE_ID` est absent ou blanc.
- Le service valide maintenant l'identifiant avant d'initialiser MediaProjection.
- Une demande invalide affiche un message et est refusée sans créer de JPEG ni écrire dans l'inbox.
- Si le service surveillait déjà le jeu, la demande invalide ne stoppe pas la surveillance. Si le service a été créé uniquement pour cette capture, il s'arrête immédiatement afin de ne pas rester un service au premier plan non promu.

Commit applicatif : `ece8f7b1918989f2b34366c547d378035af9e854`.

## Lot 459 — Test de résolution de l'identité de profil

**ÉCRIT — NON EXÉCUTÉ**
- Ajout de tests pour un ID valide, null, vide, espaces seuls et espaces autour de l'ID.
- Le test vérifie que les entrées invalides ne produisent jamais de profil par défaut.

Commit de test : `ac2c692e7321b2c61fd86ba774d017c1d29680d7`.

## Lot 460 — File d'analyse et nettoyage des images orphelines

**CORRIGÉ**
- Les nettoyeurs de captures (staging OCR, JPEG MediaProjection et fichiers temporaires) prennent désormais le verrou commun `BackupStorageCoordinator.withExclusive` pendant la lecture des références et la suppression.
- Les commits de la file d'analyse passent désormais par le même verrou.
- La création/inscription de capture MediaProjection et les opérations de sauvegarde utilisaient déjà ce verrou.
- `BackupStorageCoordinator` repose sur un `ReentrantLock` ; l'appel au verrou depuis les chemins déjà protégés est réentrant et ne provoque pas de blocage par acquisition imbriquée.

Commit de coordination initiale : `bb1a4adf03675f0a7b109d1d9011ec6eca11f8ee`.
Commit ajoutant la protection des commits de file : `0bd5b787b410f22bee4f80393b10245939f16c86`.

## Lot 461 — Ordre des verrous et absence de suppression prématurée

**AUDITÉ**
- L'ordre utilisé par le staging reste : verrou export/backup, mutex de staging, puis verrou global de stockage lors du commit de file.
- Le nettoyage ne prend pas les mutex UI locaux ; il utilise le verrou global et des règles strictes de nom, répertoire privé, références et ancienneté.
- Les fichiers nouvellement créés par le staging sont protégés par le seuil d'ancienneté de 24 heures ; la prise du verrou global ferme désormais la fenêtre de course sur les instantanés de références et les commits durables.
- Le verrou global étant réentrant, les chemins qui le reprennent ne créent pas de deadlock par réentrance.

## Lot 462 — Validation restante

**À FAIRE SUR TESTS / APPAREILS**
- Exécuter le test unitaire ajouté avec la suite complète, uniquement dans la phase de validation réservée.
- Ajouter des tests de concurrence déterministes autour de l'ajout/retrait d'une référence pendant le nettoyage et des commits de file en échec.
- Tester sur appareil la capture avec changement de profil pendant le dialogue de consentement, l'arrêt forcé et la révocation MediaProjection.
- Vérifier sur appareils/API cibles le refus d'une demande mal formée tout en conservant la surveillance active.

## Bilan

- **FAIT :** fallback de profil supprimé ; refus explicite des demandes sans identité ; commits de file et nettoyage coordonnés par le verrou commun ; rapport ajouté.
- **ÉCRIT NON EXÉCUTÉ :** test de résolution de profil.
- **À FAIRE :** tests de concurrence, tests de panne/arrêt processus et validation sur appareil.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON TOUCHÉ :** données locales/cloud, profils, captures utilisateur, secrets, migrations et projet Supabase.
- `main` reste intact. Lots K et N restent réservés à la validation finale et à la génération de l'APK.

Les corrections de code sont commitées mais ne sont pas déclarées validées par exécution.
