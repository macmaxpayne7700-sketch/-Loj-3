# Lots 1153–1172 — finition visuelle du tableau de bord

Branche : `android/rebuild-from-main`
Base : `f71b8c81ba567b2bf571f208827fea55ea3a17ec`

## Modifications intégrées

### Bannière de prison
- Hauteur adaptée à la largeur disponible : 112 dp sur téléphone et 144 dp sur grand écran.
- Coins arrondis cohérents avec les cartes du tableau de bord.
- Voile sombre en dégradé au-dessus de l'illustration pour améliorer le contraste du titre.
- Titre conservé, centré, en blanc et en graisse renforcée.
- Description d'accessibilité précisée dans les six langues déjà utilisées par le tableau de bord, en mentionnant la prison, les grilles et les miradors.
- L'image existante `bg_prison_banner` est conservée : aucun château ni nouvel élément graphique inventé.

### Préservation
- Le loup du Coach, les cartes de puissance/statistiques, les raccourcis et les quatre palettes saisonnières restent inchangés.
- Aucune donnée utilisateur, profil, capture, archive, compte, session ou donnée Supabase n'a été modifiée.

## Suivi des lots

| Lot | Contrôle | Statut |
|---|---|---|
| 1153 | Audit de la bannière existante | Réalisé |
| 1154 | Conservation du thème prison | Réalisé |
| 1155 | Adaptation de hauteur sur téléphone | Intégrée |
| 1156 | Adaptation sur grand écran | Intégrée |
| 1157 | Coins arrondis cohérents | Intégrés |
| 1158 | Contraste du titre | Dégradé sombre intégré |
| 1159 | Lisibilité du titre | Graisse renforcée, centrage conservé |
| 1160 | Description d'accessibilité | Précisée |
| 1161 | Français | Intégré |
| 1162 | Anglais | Intégré |
| 1163 | Allemand | Intégré |
| 1164 | Turc | Intégré |
| 1165 | Russe | Intégré |
| 1166 | Chinois | Intégré |
| 1167 | Loup du Coach | Préservé |
| 1168 | Cartes de puissance et statistiques | Préservées |
| 1169 | Raccourcis | Préservés |
| 1170 | Palettes saisonnières | Préservées |
| 1171 | Vérification visuelle sur appareil | À faire lors de la validation finale |
| 1172 | Validation globale du tableau de bord | Différée à la fin du chantier |

## Validation différée
- Aucun build, test automatisé, Lint, workflow Actions ou APK lancé.
- Vérification réelle du recadrage de l'image et du contraste sur téléphone/tablette à effectuer avec l'APK finale.
- Branche `main` laissée intacte.
