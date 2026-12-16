# Groupe 2893–2912 — file locale de captures et borne UTF-8

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Périmètre du groupe : fiabilité du parsing de la file de captures OCR.

## Défaut constaté

`CaptureInboxValueParser` annonçait une limite de 1 Mio, mais comparait `String.length` à cette limite. Or Kotlin/JVM mesure ici des unités UTF-16, pas des octets UTF-8. Une entrée contenant des caractères multioctets pouvait dépasser la taille mémoire prévue tout en restant sous la limite en nombre de caractères.

## Modifications enregistrées

- `CaptureInboxValueParser.kt` : ajout d'un comptage UTF-8 progressif, sans allocation d'une copie complète en `ByteArray`. Le parcours s'arrête dès que la limite est dépassée.
- Le calcul traite les paires de substitution valides comme quatre octets et les unités de substitution isolées comme le caractère de remplacement UTF-8.
- Le rejet intervient avant la construction du `JSONArray` et renvoie une file vide marquée corrompue ; aucune URI partielle n'est conservée.
- `CaptureInboxValueParserTest.kt` : ajout d'un test où la longueur en caractères reste sous 1 Mio mais où le contenu UTF-8 dépasse 1 Mio. Le test vérifie que même une URI valide placée au début n'est pas renvoyée si l'ensemble est surdimensionné.
- `docs/CLOUD_BACKUP_AUDIT.md` : ajout de la décision, du périmètre et du statut de validation.

## Commits

- Correctif principal : `1565697095543ba25057308753cb09ab8b04b871`
- Test de régression : `8cc7c6e54832c532d9be0497209a128166be12f9`
- Compatibilité explicite des bornes de substitution : `dda5e56190267726a5ffe1c3b1ba5c4e691065c8`
- Documentation : `3eb9dc11563c850015bce34583d2813e758890ec`

## Validation et limites

- Test ajouté mais **non exécuté**.
- Aucun test global, compilation, build, lint, GitHub Actions ou APK lancé.
- Aucun transfert réseau, changement de Worker ou raccordement de l'outbox effectué.
- Aucune capture réelle, file utilisateur, donnée de profil, compte, session ou donnée Supabase modifiée.
- La branche `main` doit rester inchangée ; contrôle final indiqué dans le suivi du groupe.

Les numéros 2893–2912 identifient le groupe de suivi de 20 lots ; ils ne signifient pas que 20 fonctionnalités autonomes ont été implémentées.
