# Lots 1133–1152 — finition de l'icône adaptative Android

Branche : `android/rebuild-from-main`  
Base de reprise : `82a61a36deed7ec2571696d738ebb39342fcba8f`

## Modifications intégrées

### Icône monochrome
- Remplacement du pictogramme monochrome très géométrique par une silhouette de tête de loup plus identifiable.
- Silhouette en une seule couleur, avec découpes transparentes pour les yeux et le museau afin de conserver la lecture sur les lanceurs Android à icônes thématiques.
- Format VectorDrawable conservé (108 dp, viewport 108 × 108).
- Aucun changement des quatre icônes saisonnières couleur, de leurs fonds, de leurs alias, ni du loup de couleur déjà partagé.

### Sélection saisonnière
- Le mapping existant des douze mois reste inchangé.
- Ajout de tests unitaires pour les entrées invalides (0, 13 et -1), qui doivent être rejetées au lieu de sélectionner silencieusement une saison.
- Le rafraîchissement reste local, fondé sur le calendrier de l'appareil, sans réseau ni permission supplémentaire.

## Suivi des lots

| Lot | Contrôle | Statut |
|---|---|---|
| 1133 | Audit de la silhouette monochrome | Réalisé |
| 1134 | Reconnaissance du loup en monochrome | Vecteur affiné |
| 1135 | Découpes des yeux et du museau | Intégrées |
| 1136 | Dimensions et viewport adaptatifs | 108 dp / 108 × 108 conservés |
| 1137 | Couleur unique compatible icônes thématiques | Intégrée |
| 1138 | Emblème couleur partagé | Inchangé |
| 1139 | Fonds saisonniers | Inchangés |
| 1140 | Alias Android des quatre saisons | Inchangés |
| 1141 | Mapping janvier à décembre | Test existant conservé |
| 1142 | Entrée mois 0 | Test de rejet ajouté |
| 1143 | Entrée mois 13 | Test de rejet ajouté |
| 1144 | Entrée mois négatif | Test de rejet ajouté |
| 1145 | Rafraîchissement local au lancement | Inchangé |
| 1146 | Rafraîchissement au retour au premier plan | Inchangé |
| 1147 | Permissions supplémentaires | Aucune |
| 1148 | Réseau / données personnelles | Aucun accès ajouté |
| 1149 | Compatibilité XML VectorDrawable | À confirmer au build final |
| 1150 | Rendu sur lanceur Android thématique | À vérifier sur appareil |
| 1151 | Comparaison des quatre variantes couleur | À vérifier sur appareil |
| 1152 | Validation globale de l'icône | Différée à la fin du chantier |

## Garde-fous
- Aucun build, test automatisé, Lint, workflow Actions ou APK lancé.
- Tests ajoutés mais non exécutés.
- Aucune donnée de profil, capture, archive, compte, session ou donnée Supabase modifiée.
- Branche `main` non modifiée.
