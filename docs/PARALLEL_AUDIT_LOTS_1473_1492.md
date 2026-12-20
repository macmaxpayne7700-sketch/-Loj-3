# Audit parallèle — lots 1473–1492

## Réalisation
- Amélioration de l'accessibilité du bouton de réglages de capture du tableau de bord.
- Le bouton conserve sa cible tactile de 48 dp et son action d'ouverture/fermeture.
- Ajout d'une description d'état dynamique annoncée par les lecteurs d'écran : réglages affichés/masqués.
- Les libellés d'état sont disponibles dans les six langues déjà prises en charge (FR, EN, DE, TR, RU, ZH).
- Aucun changement des permissions, de la détection du jeu, des données de profil, des actions ou de la présentation générale.

## Contrôles et limites
- Modification source enregistrée sur `android/rebuild-from-main`.
- Tests automatisés, compilation, lint et APK non exécutés conformément à la consigne de différer la validation globale jusqu'à la fin des lots.
- Aucun workflow GitHub Actions déclenché.
- La branche `main` reste inchangée.

## Suite
Poursuivre les lots suivants, puis effectuer la validation globale avant de produire l'APK de contrôle.


## Complément — audit du tableau de bord et de l'icône saisonnière

### Périmètre contrôlé
- Tableau de bord sombre : fond `#0B0F17`, surface `#121826`, texte clair et accent saisonnier.
- En-tête du Coach : mascotte loup et titre construit à partir du nom d'alliance du profil actif ; aucune alliance n'est inventée lorsque le champ est vide.
- Bannière inférieure : ressource `bg_prison_banner`, avec barreaux et miradors ; aucun château.
- Icône Android : quatre variantes saisonnières réutilisant le même emblème loup ; changement automatique selon le mois au démarrage et au retour au premier plan.
- Adaptation des raccourcis et statistiques : deux colonnes sur téléphone, grilles élargies sur tablette.
- Langues : vérification ciblée de FR, EN, DE, TR, RU, ZH et IT dans les écrans principaux examinés.

### Correction réalisée
L'audit du panneau des codes cadeaux a révélé quatre branches italiennes mal formées dans `LandsOfJailApp.kt` (préfixes de mise à jour, statut, expiration et source). Les guillemets parasites autour de `AppLanguage.IT` ont été retirés. Les textes des six autres langues sont conservés.

### Fichiers vérifiés
- `DashboardScreen.kt`, `SeasonalTheme.kt`, `SeasonalLauncherIcon.kt`
- `DashboardCoachTitle.kt`, `DashboardBannerTitle.kt`, `LandsOfJailApp.kt`
- `AndroidManifest.xml`, `bg_prison_banner.xml`, `launcher_colors.xml`
- Tests existants de disposition, de titre Coach, de bannière, d'icône saisonnière et de contraste.

### Validation différée
- Vérification statique ciblée : les quatre occurrences fautives ont disparu ; aucune occurrence restante de la forme `"AppLanguage.IT` dans les six fichiers Kotlin relus.
- Tests unitaires, compilation, Lint, APK et Actions : **non exécutés**, conformément à la consigne de regrouper les travaux avant la validation globale.
- Branche de travail : `android/rebuild-from-main`.
- `main` reste inchangée.
