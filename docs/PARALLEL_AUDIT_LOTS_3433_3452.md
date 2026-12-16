# Groupe 3433–3452 — validation bornée du journal de quarantaine des captures

Date : 16/12/2026
Branche : `android/rebuild-from-main`
Nature : correctif applicatif ciblé et test de non-régression.

## Défaut confirmé
`CaptureInboxQuarantine.decodeExisting()` vérifiait la taille du journal existant avec `existing.toByteArray(UTF_8).size`. Cette conversion allouait une copie encodée complète avant de constater que le journal dépassait 256 Kio. Une valeur SharedPreferences volumineuse pouvait donc provoquer une allocation supplémentaire disproportionnée dans le chemin de récupération.

## Correction
- Remplacement de la conversion préalable par un comptage progressif des octets UTF-8 directement sur les caractères.
- Arrêt immédiat dès que la limite de 256 Kio est dépassée.
- Gestion correcte des caractères ASCII, multioctets, paires de substitution et substituts isolés selon le remplacement UTF-8.
- Le JSON n'est décodé qu'après validation de la taille.
- Le journal trop volumineux et la valeur source restent inchangés ; aucune suppression ni quarantaine partielle.

## Test ajouté
`rejectsMultibyteOversizedExistingJournalWithoutReplacingSourceOrJournal` utilise 90 000 caractères chinois (270 000 octets UTF-8) et vérifie que l'opération est refusée sans remplacer le journal ni retirer la valeur de l'inbox.

## Validation et protection
- Test ajouté mais non exécuté.
- Aucun build, compilation, lint, APK ou workflow GitHub Actions lancé.
- Aucune capture réelle, file utilisateur, profil, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- `main` et les branches historiques restent intactes.

## Commits
- Code : `bb01e8697fe5e12cafdb4f3e932302289e593391`
- Test : `ca4b003121007f867ba09548466e37cf68f489e3`
