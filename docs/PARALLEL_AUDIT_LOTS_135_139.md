# Lots 135–139 — OCR robots, revue des données, progression et Alliance

Branche : `android/rebuild-from-main`. Audit statique des modèles, écrans et tests existants. Aucun code applicatif modifié ; aucun test, build, workflow Actions ou APK exécuté.

## Lot 135 — reconnaissance OCR locale des robots
- **AUDITÉ / ÉCART CONFIRMÉ** : `LocalOcrExtraction` expose puissance, ressources, héros et éléments incertains, mais aucun champ `robots`.
- **AUDITÉ / ÉCART CONFIRMÉ** : `parseLocalOcrText` classe correctement une capture robot (ex. Yokozuna) comme catégorie `robots`, sans produire de `RobotRecord` local. Le fallback hors-ligne identifie donc le type d'écran, pas le nom/niveau/puissance/rareté/compétences du robot.
- **GARDE-FOU PRÉSENT** : les robots restent traitables par l'analyse visuelle serveur et par l'éditeur manuel ; la fusion protège les valeurs déjà fiables.
- **À FAIRE** : obtenir un corpus de captures robots annotées (nom, niveau, puissance, rareté, compétences, niveau/description) avant de créer un parseur local. Pas de regex spéculatives à partir de mots isolés.
- **NON MODIFIÉ** : aucun robot ni modèle OCR.

## Lot 136 — affichage de l'incertitude par compétence robot
- **AUDITÉ / GARDE-FOU PRÉSENT** : `RobotSkill` porte `incertain` et `raisonIncertitude`; `applyManualRobotEdit` préserve les incertitudes des compétences existantes si l'utilisateur n'a pas confirmé toutes les données.
- **ÉCART UI CONFIRMÉ** : `RobotsScreenExtracted` affiche le nom/niveau de chaque compétence, mais n'affiche pas son indicateur d'incertitude ni sa raison. L'avertissement au niveau du robot peut apparaître, mais ne permet pas de savoir quelle compétence est concernée.
- **À FAIRE** : afficher un indicateur et le motif sur chaque compétence incertaine ; conserver la confirmation explicite globale ou prévoir une confirmation par compétence. Ajouter des tests Compose pour les deux cas.
- **NON MODIFIÉ** : aucun enregistrement robot.

## Lot 137 — calculateur de progression et inventaire confirmé
- **AUDITÉ / GARDE-FOU PRÉSENT** : calcul stable des prérequis, détection des cycles et dépendances manquantes, exclusion des coûts `NEEDS_CONFIRMATION`, séparation des stocks confirmés/non confirmés, conflit de relevés simultanés traité comme inconnu et saturation des totaux pour éviter le débordement.
- **AUDITÉ / GARDE-FOU PRÉSENT** : la synchronisation des ressources OCR n'efface pas un stock confirmé avec une observation incertaine ; le Coach conserve les données locales par profil et écrit sous verrou.
- **ÉCART FONCTIONNEL** : le calculateur est fiable pour les données fournies, mais la couverture du catalogue et l'exhaustivité des coûts par niveau restent une question de données. Les tests de calcul ne prouvent pas que chaque coût de jeu est documenté et vérifié.
- **À FAIRE** : inventaire exhaustif par domaine/niveau, source et date de vérification ; signaler visuellement les coûts communautaires et les étapes incomplètes ; tests d'intégration de sauvegarde après changement de profil et capture OCR.
- **NON MODIFIÉ** : aucun objectif, stock ou catalogue.

## Lot 138 — recommandations Trial Cage et Tumult
- **AUDITÉ / GARDE-FOU PRÉSENT** : le texte Coach distingue chef de ralliement et participant ; les ratios Cage sont présentés comme candidats à vérifier, et les consignes Tumult séparent joueurs en ligne et tourelles sans prétendre à un ratio universel.
- **ÉCART DE DONNÉES** : les recommandations dépendent des héros/compétences réellement confirmés dans le profil et de la capacité de marche ; l'audit statique ne valide pas les effets réels en combat ni la supériorité d'une composition.
- **À FAIRE** : exiger les niveaux/compétences confirmés pour les bonus conditionnels (notamment Ada) ; enregistrer des rapports anonymisés par rôle et comparer dégâts/bonus avant de promouvoir un ratio. Garder séparés chef, participant, garnison, renfort et tourelles.
- **NON MODIFIÉ** : aucun ratio ou conseil de combat.

## Lot 139 — droits et synchronisation de l'Alliance
- **AUDITÉ / GARDE-FOU PRÉSENT** : les droits UI sont dérivés du rang serveur, jamais du rang local ; R4/R5 disposent des fonctions d'officier, et seuls R5 ou développeur confirmé R4 obtiennent la gestion des rangs/messages.
- **AUDITÉ / GARDE-FOU PRÉSENT** : au changement d'alliance liée ou de compte, l'écran vide les données cloud et privilèges avant de recharger les données de la nouvelle alliance ; l'échec de vérification de rang remet les permissions à zéro.
- **À FAIRE** : tests instrumentés changement de compte/alliance pendant chargement, réponse réseau retardée de l'ancienne alliance, rang révoqué pendant une action et cohérence des données locales/cloud.
- **NON MODIFIÉ** : aucun membre, rang, adhésion, message ou annonce.

## Bilan des lots 135–139
- **FAIT / AUDITÉ** : limites OCR robot, préservation de l'incertitude, robustesse du calculateur Coach et dérivation des permissions Alliance.
- **ÉCARTS À CORRIGER** : OCR robot local absent ; incertitude par compétence non visible ; couverture des coûts et preuves de combat à compléter.
- **À FAIRE** : corpus OCR annoté, amélioration de l'écran Robots, validation du catalogue, tests de changement de compte/alliance et essais Coach sur rapports réels.
- **NON EXÉCUTÉS** : tous les tests, compilation, lint, build, Actions et APK.
- Aucune donnée utilisateur, profil, robot, stock, compte, rang, message ou donnée Supabase modifié/supprimé.
