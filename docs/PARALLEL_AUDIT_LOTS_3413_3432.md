# Groupe 3413–3432 — progression bornée des lectures d’archives

## Périmètre
Correctif ciblé du flux physique borné utilisé pendant la lecture des archives ZIP de sauvegarde. Ce groupe poursuit le chantier de fiabilité des sauvegardes sans répéter les correctifs précédents sur les copies d’images ou les lecteurs de texte bornés.

## Défaut confirmé
`MaxBytesInputStream.read(buffer, offset, length)` transmettait directement un résultat `0` du flux source lorsque la longueur demandée était non nulle. Certains flux personnalisés ou atypiques peuvent renvoyer temporairement zéro sans fin de flux. Un consommateur ZIP ou une copie générique peut alors répéter la lecture sans progression.

## Correction
- Lorsque la lecture en bloc renvoie zéro, le wrapper tente une lecture unitaire.
- La lecture unitaire respecte le même plafond physique : elle n’est tentée que lorsqu’au moins un octet reste autorisé.
- Si un octet est obtenu, il est placé à l’offset demandé et le compteur est incrémenté d’une unité.
- Si la source est réellement terminée, le wrapper renvoie `-1`.
- Les contrôles existants de dépassement physique, de plage du buffer, de skip et d’interdiction mark/reset restent en place.

## Non-régression ajoutée
`boundedArchiveStreamForcesProgressAfterZeroLengthBulkRead` simule une source dont la première lecture en bloc renvoie zéro, puis fournit trois octets. Le test vérifie que la copie progresse, restitue exactement les octets et atteint la fin du flux.

## Validation
- Tests ajoutés mais non exécutés conformément à la consigne de différer la validation globale.
- Aucun build, compilation, lint, APK ou workflow GitHub Actions lancé.
- Aucune donnée utilisateur, capture, archive, profil, session, jeton ou donnée Supabase modifiée ou supprimée.
- Branche de travail uniquement : `android/rebuild-from-main`. `main` et les branches historiques restent intactes.

## Commits
- Code : `253e5b6287d6bafda8c21db86245f7334646d992`
- Test : `a8036136d9a7f332e771eb2c1bdd4dff9907b7fc`
