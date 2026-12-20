# Lot 432 — provenance des compétences héros en édition partielle

Date : 2026-12-14  
Branche : `android/rebuild-from-main`

## Défaut corrigé

Lors d'une édition manuelle partielle d'un héros, une compétence nouvellement ajoutée ou dont le niveau/la description/l'icône avait changé pouvait rester marquée comme confirmée sans revue complète.

## Correction

- Une compétence nouvelle est marquée incertaine tant que `confirmAllData` n'est pas explicitement vrai.
- Une compétence modifiée (niveau, description ou icône) repasse en vérification.
- Une compétence existante, inchangée et déjà confirmée conserve son état confirmé.
- Une compétence précédemment incertaine le reste jusqu'à confirmation complète.
- La confirmation complète conserve son comportement : elle lève l'incertitude du héros et de ses compétences.

## Régressions ajoutées

- `newlyAddedHeroSkillRemainsUncertainUntilFullReview`
- `changedHeroSkillBecomesUncertainButUnchangedConfirmedSkillStaysConfirmed`

## Validation

Tests ajoutés mais non exécutés. Aucun build, workflow Actions ou APK lancé. Aucune donnée locale, capture, sauvegarde cloud ou donnée Supabase modifiée.
