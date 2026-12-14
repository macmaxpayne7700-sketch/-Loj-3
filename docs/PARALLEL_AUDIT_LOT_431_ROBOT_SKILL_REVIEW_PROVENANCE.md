# Lot 431 — provenance des compétences robot ajoutées manuellement

Date : 2026-12-14  
Branche : `android/rebuild-from-main`

## Défaut corrigé

Dans `applyManualRobotEdit`, une compétence nouvellement ajoutée pouvait être enregistrée avec `incertain = false` lorsque la confirmation globale de la fiche n'était pas cochée. La fiche robot restait incertaine, mais la compétence apparaissait comme confirmée alors qu'elle n'avait aucune provenance fiable.

## Correction

- Une compétence absente de la fiche précédente reste incertaine tant que `confirmAllData` n'est pas explicitement vrai.
- Une compétence déjà confirmée dans la fiche précédente conserve son état confirmé lors de la modification d'un autre champ.
- Une compétence précédemment incertaine conserve son incertitude et sa raison si disponible.
- La confirmation explicite complète reste le seul chemin qui lève l'incertitude sur toutes les compétences.

## Régression ajoutée

`RobotRecordMergeTest.newlyAddedSkillRemainsUncertainUntilExplicitFullReview` vérifie l'état incertain et le motif affiché pour une compétence nouvellement ajoutée sans revue complète.

## Limites / validation

- Tests écrits, non exécutés dans ce lot.
- Aucun build, workflow GitHub Actions ou APK lancé.
- Aucune donnée locale, capture, sauvegarde cloud ou donnée Supabase modifiée.
- Ce lot ne valide pas encore l'OCR robot réel : les statistiques et compétences détectées doivent toujours être confirmées dans l'interface.
