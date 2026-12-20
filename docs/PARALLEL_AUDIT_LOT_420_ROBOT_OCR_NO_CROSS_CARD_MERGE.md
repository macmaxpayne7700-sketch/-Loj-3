# Lot 420 — Protection OCR contre le mélange de fiches robots

## Correction intégrée

Le Lot 419 avait permis de fusionner plusieurs lignes qui répétaient le même nom de robot. La relecture a identifié une ambiguïté non résolue : une capture composite peut contenir plusieurs fiches portant la même identité. Sans boîtes OCR, coordonnées ni segmentation fiable, il est impossible de prouver que deux lignes appartiennent à une seule fiche.

Le parseur revient donc à une politique conservatrice :
- une seule occurrence est retenue par identité reconnue dans une extraction locale ;
- les statistiques sur les lignes suivantes ne sont pas associées automatiquement ;
- une ligne de puissance/rareté sans identité robot est ignorée ;
- les robots restent marqués à vérifier après OCR.

## Régression

Le test `doesNotMergeRepeatedRobotIdentityWithoutLayoutEvidence` vérifie qu'une seconde ligne avec le même nom et des statistiques explicites ne complète pas la première fiche en l'absence de preuve spatiale.

## Limites

Cette protection empêche le mélange par fusion naïve, mais ne permet pas de reconnaître plusieurs exemplaires d'un même robot dans une seule capture. Il faut conserver les boîtes OCR et segmenter les fiches avant toute association de champs. Puissance, rareté, compétences, bonus/modules et portraits restent incomplets.

Tests écrits mais non exécutés. Aucun build, lint, GitHub Actions, APK ou modification Supabase.
