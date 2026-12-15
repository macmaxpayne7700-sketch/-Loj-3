# Audit parallèle — lots 1233 à 1252

## Objectif
Vérifier la lisibilité du tableau de bord sombre avec les quatre accents saisonniers déjà retenus, sans modifier inutilement la direction visuelle validée.

## Vérification du thème
Le thème Compose utilise la surface sombre `#121826`. Les accents saisonniers proviennent de `SeasonalTheme.kt` et restent cohérents avec les saisons :
- Hiver — bleu glacier `#60A5FA`
- Printemps — vert `#4ADE80`
- Été — or `#FBBF24`
- Automne — cuivre `#F97316`

Contraste calculé selon la formule WCAG entre chaque accent et la surface `#121826` :
| Saison | Contraste |
| --- | ---: |
| Hiver | 6,97:1 |
| Printemps | 10,18:1 |
| Été | 10,62:1 |
| Automne | 6,33:1 |

Les quatre couleurs dépassent le seuil de 4,5:1 pour le texte normal. Aucune modification de couleur n'est nécessaire : les accents existants sont conservés.

## Modification réalisée
- Ajout d'un test automatisé dans `SeasonalThemeTest.kt` qui vérifie le contraste des douze mois contre la surface réelle du tableau de bord.
- Les tests existants de correspondance mois/saison et de rejet des mois invalides sont conservés.
- Aucun changement des données, des profils, des sauvegardes, de Supabase ou de la bannière prison.
- La direction visuelle reste : interface sombre, panneaux lumineux, loup du Coach et bannière prison avec grilles et miradors.

## Validation différée
- Test ajouté, non exécuté.
- Aucun build, APK, test global, Lint ou workflow Actions lancé, conformément à la consigne de validation finale après les lots.
- Branche de travail : `android/rebuild-from-main`.
- Branche `main` laissée intacte.
