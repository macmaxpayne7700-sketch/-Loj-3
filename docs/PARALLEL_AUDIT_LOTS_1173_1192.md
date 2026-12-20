# Lots 1173–1192 — lisibilité des cartes et adaptation responsive

Branche : `android/rebuild-from-main`
Base : `5a3948f6a7d5fd010eece532a2027fc07a9bca15`

## Modifications intégrées

### Cartes de raccourcis
- Hauteur minimale portée de 132 dp à 144 dp pour donner plus d'espace aux contenus.
- Espacement intérieur porté à 14 dp.
- Titres autorisés sur deux lignes au lieu d'être limités à une seule.
- Descriptions autorisées sur trois lignes afin de limiter les libellés tronqués dans les langues les plus longues.
- Actions de navigation et icônes conservées.

### Cartes de statistiques
- Libellés autorisés sur deux lignes afin de mieux présenter les traductions longues sans les couper systématiquement.

### Mise en page et thèmes
- Vérification du seuil responsive commun : téléphone/format compact sous 720 dp, tablette à partir de 720 dp.
- Vérification des quatre fonds saisonniers déjà présents : hiver `#101827`, printemps `#14251D`, été `#2B2412`, automne `#2B1B14`.
- Mapping saisonnier par mois existant conservé, sans modifier la sélection automatique.
- Aucun changement des images, du loup, de la bannière prison ou des données de profil.

## Suivi des lots

| Lot | Contrôle | Statut |
|---|---|---|
| 1173 | Audit des cartes de raccourcis | Réalisé |
| 1174 | Hauteur minimale des raccourcis | 144 dp intégrés |
| 1175 | Espacement intérieur | 14 dp intégrés |
| 1176 | Titres de raccourcis multiligne | Deux lignes autorisées |
| 1177 | Descriptions longues | Trois lignes autorisées |
| 1178 | Libellés des statistiques | Deux lignes autorisées |
| 1179 | Actions des raccourcis | Conservées |
| 1180 | Icônes des raccourcis | Conservées |
| 1181 | Seuil téléphone / tablette | 720 dp confirmé |
| 1182 | Colonnes des raccourcis | 2 / 3 conservées |
| 1183 | Colonnes des statistiques | 2 / 4 conservées |
| 1184 | Cas largeur 0 dp | Test ajouté |
| 1185 | Cas largeur compacte 320 dp | Test ajouté |
| 1186 | Frontière 719 dp | Test ajouté |
| 1187 | Frontière 720 dp | Test ajouté |
| 1188 | Fond hiver | Présent et vérifié |
| 1189 | Fond printemps | Présent et vérifié |
| 1190 | Fond été | Présent et vérifié |
| 1191 | Fond automne | Présent et vérifié |
| 1192 | Validation sur appareil | Différée à l'APK finale |

## Validation différée
- Tests unitaires ajoutés mais non exécutés.
- Aucun build, Lint, workflow Actions ou APK lancé.
- La vérification du rendu réel, des tailles de texte et des quatre icônes sur appareil reste à faire lors de la validation finale.
- Branche `main` laissée intacte.
