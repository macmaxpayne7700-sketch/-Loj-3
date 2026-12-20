# Lots 648–652 — audit interface, robots, ressources et langues

Branche : `android/rebuild-from-main`
Base : `4131531460e85da94f6ea7439e17d0495eff6a2b`

Audit statique des fichiers UI. Aucun test, build, lint ou workflow n'a été exécuté.

## Lot 648 — tableau de bord et navigation
**CODE PRÉSENT.** `DashboardScreenExtracted` expose des actions dédiées vers Héros, Robots, Ressources, Événements, Codes, Idées, Alliance et Paramètres. Il affiche également les données de profil et les indicateurs de suivi. L'audit confirme les points d'entrée UI, pas la parité visuelle exacte avec l'ancienne version de référence.

## Lot 649 — édition manuelle Héros / Robots
**PARTIEL.** `RobotsScreenExtracted` fournit ajout, modification, suppression et champs nom/niveau/puissance/rareté/compétences. La confirmation explicite des données est prévue pour lever l'incertitude. L'existence de ce formulaire ne valide pas l'extraction OCR automatique des compétences. La parité du formulaire Héros et ses contrôles doivent être vérifiés séparément.

## Lot 650 — ressources, préparation SvS et objectifs
**CODE PRÉSENT.** `ResourcesScreenExtracted` reçoit l'inventaire, les cases de préparation SvS, les objectifs de puissance/troupes/ressources, ainsi que la progression bâtiments/laboratoire. Reste à vérifier les libellés, la persistance et la cohérence des valeurs sur appareil.

## Lot 651 — Paramètres, Idées, Codes et déconnexion
**POINTS D'ENTRÉE PRÉSENTS, PARITÉ À VÉRIFIER.** Le tableau de bord expose les callbacks vers Paramètres, Idées et Codes. `SettingsScreenExtracted` inclut les contrôles de langue, permissions, sauvegardes/restauration cloud et une action de déconnexion. Il faut encore contrôler l'ensemble des états d'erreur et les confirmations utilisateur.

## Lot 652 — matrice des langues UI vs OCR
**À FAIRE.** Le code OCR dispose de routes spécialisées pour chinois, japonais et coréen, et d'un passage Tesseract optionnel pour le russe. Cela ne prouve pas que toutes les chaînes UI soient traduites dans ces langues. Les écrans Robots utilisent des listes de libellés par langue, mais une matrice exhaustive de toutes les pages et langues n'a pas été établie dans cet audit. Ne pas confondre langues de reconnaissance OCR et langues d'interface.

## Conclusion
Lots 648–652 : **audit documenté, présence de plusieurs fonctions UI confirmée, parité complète et matrice linguistique non validées**. Aucun code applicatif modifié dans ce lot. Aucun accès ou changement Supabase distant. `main` reste intacte.
