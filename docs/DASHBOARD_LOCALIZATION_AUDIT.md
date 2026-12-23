## Validation réelle du rendu — contrôle Android #71 (23/12/2026)

Le contrôle #71 a exécuté `DashboardPreviewRenderTest` sur un émulateur Android et a récupéré les deux PNG via MediaStore/ADB.

- `dashboard-preview.png` — 1080 × 1920 : en-tête, bannière prison, fiche joueur, titre Coach lié à l'alliance du profil de démonstration, mascotte loup de 44 dp et suivi du Coach.
- `dashboard-shortcuts-preview.png` — 1080 × 1920 : huit raccourcis colorés en deux colonnes, avec descriptions et panneau d'actions de capture. La capture commence au milieu du défilement pour montrer l'ensemble des huit cartes.
- Les deux images ont été ouvertes et inspectées. Les huit raccourcis sont visibles, les textes sont lisibles et les cartes ont un contraste distinct.
- Résultat du contrôle : 1 193 tests unitaires Debug et 5 tests instrumentés, tous réussis. Cela valide le rendu sur l'émulateur et le contenu capturé, mais ne constitue pas encore une recette sur téléphone/tablette physique, ni une validation de toutes les traductions de chaque sous-écran.
- Le visuel du tableau de bord est validé sur l'émulateur pour cette composition. La recette multi-tailles, paysage/tablette, navigation complète et launcher physique reste à effectuer.

# Audit de localisation du tableau de bord — lots 2933–2952

Branche : `android/rebuild-from-main`

## Contrat des sept langues

Le tableau de bord utilise `dashboardText` pour sélectionner les libellés FR, EN, DE, TR, RU, ZH et IT. Son paramètre italien avait une valeur par défaut égale à l'anglais. Cette valeur de secours pouvait masquer un nouvel appel incomplet : l'écran aurait semblé fonctionner, mais certains libellés seraient restés en anglais en italien.

Le paramètre italien est maintenant obligatoire et la fonction est accessible aux tests du module. Les 48 appels relevés dans `DashboardScreen.kt` fournissent explicitement leurs huit arguments (langue + sept traductions). Un test de non-régression vérifie que la sélection IT renvoie bien la chaîne italienne fournie, distincte de l'anglais.

## Validation

Test ajouté, non exécuté. Aucun build, compilation, lint, GitHub Actions ou APK lancé. Aucun profil, compte, capture, session ou donnée Supabase modifié. `main` inchangée.

## Lot visuel prioritaire — finition du tableau de bord (22/12/2026)

- État constaté avant ce lot : le tableau de bord Compose existait déjà, avec bannière prison responsive (112 dp sur téléphone / 144 dp sur grand écran), huit raccourcis colorés, loup du Coach compact (44 dp), identité de l'alliance issue du profil actif et accents saisonniers. La présentation n'était toutefois pas encore validée par une capture d'émulateur ; il ne faut donc pas la considérer comme « visuel final approuvé ».
- Finition appliquée : éclaircissement de la palette bleu nuit des surfaces du tableau de bord (#081E36, #103456, #17466B) et du dégradé de fond (#0A2948 → bleu nuit → #12395B), en conservant les accents saisonniers et les contrastes des raccourcis.
- Les sous-écrans continuent d'hériter du thème global saisonnier de LandsOfJailApp ; les écrans déjà raccordés à MaterialTheme.colorScheme conservent donc les accents saisonniers coordonnés. Cette passe ne prétend pas avoir redessiné chaque sous-écran individuellement.
- Tests ajoutés/ajustés : seuil de contraste des raccourcis sur la nouvelle surface, seuils de contraste des accents saisonniers, hauteur responsive de la bannière, taille compacte du loup et lien du Coach avec l'alliance active.
- Fichiers modifiés : DashboardScreen.kt, DashboardLayoutTest.kt, SeasonalThemeTest.kt.
- Le rendu instrumenté Compose existe déjà dans DashboardPreviewRenderTest.kt et le workflow manuel nightly-android-checks.yml sait récupérer deux PNG réels. Il n'a pas été lancé dans ce lot ; aucune capture réelle n'est donc disponible pour validation visuelle humaine.
- Statut : finition de code en cours, visuel non encore validé/figé. Avant APK final, exécuter les tests unitaires et le rendu sur émulateur, récupérer les deux PNG (en-tête et raccourcis), les examiner puis faire valider le rendu. Aucun changement sur main.
