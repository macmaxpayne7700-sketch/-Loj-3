# Lot 407 — audit transversal des langues

Date : 14/12/2026
Branche : `android/rebuild-from-main`
Statut : **AUDIT DOCUMENTÉ — restauration 9 langues non implémentée.**

## État réellement présent

- `AppLanguage` dans `model/GameModels.kt` expose exactement six langues : FR, TR, RU, ZH, DE et EN.
- Le sélecteur de `SettingsScreenExtracted` parcourt `AppLanguage.entries` : seules ces six langues sont sélectionnables.
- Le sélecteur réutilisé dans `LandsOfJailApp.kt` parcourt la même enum : même limite.
- `SettingsScreenExtracted.t(...)` possède six variantes de traduction.
- `ImprovementRequestsScreen.localizedUiText(...)` possède sept paramètres (FR, EN, DE, TR, RU, ZH, IT), mais son `when` ne traite que les six valeurs de l'enum ; l'italien n'est donc pas sélectionnable par l'application.
- `AllianceScreenRestored.kt` contient des chaînes avec neuf variantes FR/EN/DE/TR/RU/ZH/IT/JA/KO, mais ces chaînes isolées ne constituent pas une prise en charge complète : l'enum et le sélecteur restent à six langues.
- Des branches multilingues du Coach et d'autres écrans utilisent également des `when(AppLanguage)` exhaustifs sur les six valeurs actuelles.

## Risque d'une correction superficielle

Ajouter simplement IT/JA/KO à l'enum ferait échouer ou rendrait incomplets de nombreux `when` et fonctions de traduction. Cela ne garantit pas non plus la traduction des notifications, messages système, OCR, ressources Android, données serveur et contenus de secours.

## Plan de restauration requis

1. Définir les codes stables et les libellés de neuf langues (FR, EN, DE, TR, RU, ZH, IT, JA, KO).
2. Inventorier toutes les fonctions `when(AppLanguage)`, fonctions à paramètres de traduction et textes codés en dur.
3. Compléter les chaînes Settings, Alliance, Ideas, Codes, Coach, notifications et erreurs avant de rendre les trois langues visibles.
4. Vérifier la langue des données OCR/serveur séparément de la langue de l'interface.
5. Ajouter des tests de couverture garantissant qu'aucun écran clé ne retombe silencieusement en français/anglais.
6. Préserver la valeur de langue enregistrée et prévoir un fallback sûr pour les anciens profils.

## Décision

Ne pas ajouter les trois entrées à `AppLanguage` tant que les branches exhaustives et les chaînes critiques ne sont pas prêtes. Une entrée visible mais partiellement traduite serait une régression fonctionnelle.

## Validation

- Six langues actuellement sélectionnables : **CONFIRMÉ**.
- Italien/Japonais/Coréen complets : **NON CONFIRMÉ / NON DISPONIBLES globalement**.
- Modification de code dans ce lot : **AUCUNE**.
- Tests, build, Actions et APK : **NON EXÉCUTÉS**.
