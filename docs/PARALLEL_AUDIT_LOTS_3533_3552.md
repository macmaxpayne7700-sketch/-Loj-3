# Audit parallèle — lots 3533–3552

## Périmètre
Validation des métadonnées de taille des archives ZIP cloud dans `SupabaseAuthRepository.kt`. Branche : `android/rebuild-from-main`.

## Défaut confirmé
`parseCloudProfileArchiveSize()` vérifiait le format numérique de la chaîne distante avec une expression régulière avant d'appliquer la limite métier de 160 Mio. Une chaîne numérique arbitrairement longue était donc entièrement parcourue avant d'être rejetée par la conversion ou la limite.

## Correction
- Ajout d'une borne de longueur à 9 chiffres avant l'expression régulière et la conversion.
- La borne couvre la taille maximale autorisée : 160 Mio = 167772160 octets.
- Conservation du contrôle numérique strict et de la plage métier de 1 à 160 Mio.

## Test ajouté
`excessivelyLongCloudArchiveSizeMetadataIsRejectedBeforeNumericParsing` vérifie le rejet d'une métadonnée composée de 100 000 chiffres.

Test écrit mais non exécuté.

## Commits
- Correctif : `c0051c4f67e855e92d1500387bc4ce402f7ac46d`
- Test : `33ad155ecd1ae0bc474904c2dfa914ead59e76c6`
- Audit cloud : `a9ab89c0ca21d8631ab0ef32a6480317caf3c755`

## Validation différée
Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucun profil, archive utilisateur, capture, compte, session, jeton ou donnée Supabase modifié ou supprimé. `main` et les branches historiques restent intactes.

## À reprendre
La validation finale devra exécuter les tests du parseur et le parcours d'historique cloud avec métadonnées valides, manquantes, mal formées et hors limites.
