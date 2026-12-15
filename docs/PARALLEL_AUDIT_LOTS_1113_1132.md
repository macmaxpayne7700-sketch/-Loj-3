# Lots 1113–1132 — hiérarchie visuelle du tableau de bord

Branche : `android/rebuild-from-main`  
Base de reprise : `42edfd5f32c0643c49e2f7aa6da03bdc9ab5eae9`

## Modifications intégrées

### Tableau de bord
- Marge intérieure horizontale et verticale sur le contenu défilant pour éviter que les cartes touchent les bords.
- Vue d'ensemble adaptative : deux colonnes sur téléphone et quatre sur tablette.
- Raccourcis adaptatifs : deux colonnes sur téléphone et trois sur tablette.
- Largeur maximale du contenu maintenue à 1000 dp.
- Carte d'accueil conservant le loup, le nom du profil et l'identité Coach.
- Carte de puissance conservée ; les données proviennent toujours du profil actif, et l'état incertain ouvre l'historique.
- Cartes de statistiques et raccourcis avec surfaces du thème, coins arrondis et relief cohérent.
- **Modification de cette reprise** : ajout de bordures fines à faible opacité sur les panneaux d'accueil, de puissance, les indicateurs et les raccourcis. La teinte vient de `MaterialTheme.colorScheme.primary`, donc elle suit le thème standard ou saisonnier sans palette saisonnière codée en dur.
- Les interactions, les données du profil, les libellés, les actions de capture et la navigation ne sont pas modifiés.

### Identité visuelle
- Loup conservé comme emblème commun du Coach et des quatre icônes saisonnières.
- Bannière basse `bg_prison_banner` conservée : univers prison, grilles et miradors, pas de château.
- Couleur standard maintenue comme référence ; les saisons modifient les accents/décorations sans changer l'identité.

### Couverture de test et responsive
- Tests unitaires existants pour les raccourcis : 360/600/719 dp = deux colonnes ; 720/900/1200 dp = trois colonnes.
- Tests unitaires existants pour les indicateurs : 360/600/719 dp = deux colonnes ; 720/900/1200 dp = quatre colonnes.
- Ces tests sont écrits mais volontairement non exécutés ; la validation globale reste différée.

## Lots 1113–1132 — suivi

| Lot | Contrôle | Statut |
|---|---|---|
| 1113 | Hiérarchie de la carte d'accueil | Code présent ; bordure/relief renforcés |
| 1114 | Identité du Coach et loup | Présent, conservé |
| 1115 | Carte puissance et niveau Prison/QG | Présent, style renforcé |
| 1116 | Badge « À vérifier » et accès historique | Présent, conservé |
| 1117 | Indicateurs Héros/Robots/Ressources/Captures | Présents, style renforcé |
| 1118 | Grille téléphone | Deux colonnes, tests écrits |
| 1119 | Grille tablette | Quatre indicateurs, tests écrits |
| 1120 | Raccourcis téléphone | Deux colonnes, tests écrits |
| 1121 | Raccourcis tablette | Trois colonnes, tests écrits |
| 1122 | Cohérence des panneaux | Bordures et relief ajoutés |
| 1123 | Accents saisonniers | Liés au thème Material 3 |
| 1124 | Apparence standard de référence | Conservée |
| 1125 | Actions capture et permissions | Conservées, non retouchées |
| 1126 | Bannière prison | Ressource existante conservée |
| 1127 | Loup commun aux icônes | Ressources existantes conservées |
| 1128 | Mapping des quatre saisons | Test des douze mois déjà présent |
| 1129 | Icône monochrome adaptative | Ressource présente ; rendu réel à vérifier |
| 1130 | Six langues actives du dashboard | Conservées |
| 1131 | Tests des seuils responsive | Présents, non exécutés |
| 1132 | Validation visuelle téléphone/tablette/lanceur | À faire sur appareils réels en fin de chantier |

## Contrôles de fin de chantier
- Rendu réel sur téléphone compact, téléphone large et tablette, en portrait et paysage.
- Contraste des surfaces et accents avec les quatre palettes saisonnières.
- Lisibilité de l'icône monochrome adaptative sur un lanceur Android utilisant les icônes thématiques.
- Contrôle visuel des quatre icônes saisonnières sur appareil ; le mapping mensuel ne remplace pas ce contrôle.

## Garde-fous et preuves
- Fichier de code modifié : `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt`.
- Tests consultés : `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardLayoutTest.kt`.
- Aucune donnée de profil, capture, archive, compte, session ou donnée Supabase modifiée.
- Aucun build, test automatisé, Lint, workflow Actions ou APK lancé.
- Branche `main` non modifiée.
