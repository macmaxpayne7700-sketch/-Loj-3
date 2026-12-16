# Audit parallèle — lots 3713–3732

## Périmètre : tableau de bord, accessibilité et adaptation d'écran

Fichiers examinés :
- `DashboardScreen.kt`
- `DashboardShortcutAccessibility.kt`
- `DashboardShortcutAccessibilityTest.kt`
- `DashboardBannerTitle.kt`
- `DashboardWelcomeLabel.kt`
- `DashboardWelcomeLabelTest.kt`
- `DashboardLayoutTest.kt`

### Contrôles effectués
- Les cartes de statistiques exposent un libellé combinant titre et valeur via les sémantiques Compose avec fusion des descendants.
- Les raccourcis exposent un libellé combinant titre et description, avec rôle bouton sur la surface cliquable.
- Les espaces ordinaires et Unicode sont normalisés pour les annonces TalkBack, notamment espaces insécables et idéographiques.
- Les libellés de bienvenue et de bannière couvrent les sept langues représentées dans `AppLanguage` (FR, EN, DE, TR, RU, ZH, IT).
- Les seuils de disposition sont couverts : deux colonnes sur téléphone, trois raccourcis/quatre statistiques sur tablette à partir de 720 dp ; les actions de capture s'empilent sous 420 dp.
- Les tests existants couvrent les valeurs limites, les espaces Unicode, les libellés vides et les traductions.

### Résultat
Aucun défaut fonctionnel supplémentaire n'a pu être confirmé dans ce périmètre à partir du code et des tests inspectés. Aucun changement de code n'est donc introduit artificiellement. Les tests existants restent à exécuter lors de la phase de validation finale ; l'inspection statique ne remplace pas un essai TalkBack ni une vérification sur téléphone/tablette.

## Validation différée
Rapport documentaire enregistré sur `android/rebuild-from-main`. Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucune donnée utilisateur, capture, profil, compte ou donnée Supabase modifiée ou supprimée. `main` et les branches historiques restent intactes.
