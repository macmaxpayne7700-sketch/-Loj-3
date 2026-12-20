# Lot 433 — isolation des identifiants de ressources de progression

Date : 2026-12-14  
Branche : `android/rebuild-from-main`

## Audit

Relecture croisée de `ProgressionCoach.calculate`, `canonicalProgressionResourceId` et des tests de stock.

Points vérifiés :
- les coûts `NEEDS_CONFIRMATION` sont exclus des totaux calculables ;
- seuls les stocks confirmés alimentent le calcul du manque ;
- des observations confirmées de même date mais contradictoires restent inconnues ;
- les alias connus FR/DE/TR/RU/ZH/JA/KO sont normalisés ;
- les libellés personnalisés en écriture non latine sont conservés au lieu d'être rabattus sur un identifiant vide.

## Renforcement ajouté

Ajout du test `unknownNonLatinResourceNamesRemainDistinctInProgressionTotals` : deux ressources personnalisées japonaises distinctes doivent conserver chacune leur propre total et leur propre stock.

Aucune modification de données de jeu ni de catalogue de coûts. Aucun chiffre de coût non vérifié ajouté.

## Validation

Test écrit, non exécuté. Aucun build, workflow Actions ou APK lancé.
