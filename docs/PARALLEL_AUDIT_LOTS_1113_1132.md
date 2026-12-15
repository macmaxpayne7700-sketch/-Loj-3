# Lots 1113–1132 — hiérarchie visuelle et adaptation des écrans

Branche : `android/rebuild-from-main`  
Base de reprise : `42edfd5f32c0643c49e2f7aa6da03bdc9ab5eae9`

## Modifications intégrées

### Tableau de bord
- Ajout d'une marge intérieure horizontale et verticale au contenu défilant pour éviter que les cartes touchent les bords sur téléphone.
- Espacement vertical légèrement harmonisé entre les sections.
- La zone « Vue d'ensemble » devient adaptative : deux colonnes sur téléphone et quatre sur tablette.
- Les cartes d'indicateurs utilisent la surface du thème Material 3 et l'accent principal du thème ; elles conservent les valeurs issues du profil, sans recalcul.
- Les raccourcis restent à deux colonnes sur téléphone et trois sur tablette.
- La carte de puissance du profil, le loup du Coach et la bannière prison restent présents.

### Couverture de test
- Ajout d'un test unitaire de seuils pour la grille d'indicateurs : 360/600/719 dp = deux colonnes ; 720/900/1200 dp = quatre colonnes.
- Les tests sont écrits mais volontairement non exécutés : la validation globale reste différée.

## Points visuels restant à vérifier en fin de chantier
- Rendu réel sur téléphone compact, téléphone large et tablette, en portrait et paysage.
- Contraste réel des surfaces et accents avec les quatre palettes saisonnières.
- Lisibilité de l'icône monochrome adaptative sur un lanceur Android utilisant les icônes thématiques.
- Contrôle visuel des quatre icônes saisonnières sur appareil ; le mapping des mois est couvert par le test existant, mais pas leur rendu réel.

## Garde-fous
- Loup conservé comme emblème commun.
- Bannière prison, barreaux et miradors conservée ; aucun château.
- Couleur standard maintenue comme référence, saisons limitées aux accents et décorations.
- Aucune donnée de profil, capture, archive, compte, session ou donnée Supabase modifiée.
- Aucun build, test automatisé, Lint, workflow Actions ou APK lancé.
- Branche `main` non modifiée.
