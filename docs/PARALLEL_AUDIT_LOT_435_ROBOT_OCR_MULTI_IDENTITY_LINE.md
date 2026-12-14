# Lot 435 — empêcher le partage de statistiques entre robots sur une ligne OCR

Date : 2026-12-14  
Branche : `android/rebuild-from-main`

## Défaut reproduit par inspection

Le parseur recherchait chaque nom connu séparément sur une ligne, puis associait à chacun les mêmes libellés de niveau, puissance et rareté. Une ligne OCR fusionnant deux cartes pouvait donc copier les statistiques d'un robot vers l'autre.

## Correction

- Le parseur collecte d'abord toutes les identités robot présentes sur la ligne.
- Si une seule identité canonique est présente, les champs explicitement libellés sur cette ligne restent extractibles et incertains jusqu'à revue.
- Si plusieurs identités distinctes sont présentes, les robots sont conservés comme identités candidates, mais niveau, puissance et rareté ne sont attribués à aucun d'eux.
- Les alias d'une même identité (ex. Phantom Cat / Chat Fantôme) restent dédupliqués par identité canonique.
- Aucun rapprochement entre lignes ni aucune compétence ne sont inventés.

## Régression

`doesNotShareSameLineStatsAcrossTwoRobotIdentities` vérifie qu'une ligne contenant Yokozuna et Ranger avec un niveau, une puissance et une rareté ne distribue aucune de ces valeurs aux deux robots.

## Limites / validation

Test écrit, non exécuté. Pas de build, workflow Actions ou APK. Pas de corpus réel ni de géométrie OCR ajoutés. Les compétences et modules restent à restaurer/extraire avec preuve de rattachement à une carte.
