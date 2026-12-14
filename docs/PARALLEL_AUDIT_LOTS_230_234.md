# Lots 230 à 234 — comparaison ancienne application et branche Android cible

Branche cible : `android/rebuild-from-main`
Référence historique consultée : `Macfly125/Land-of-jail-assistante-`, branche `main` (dernier push du dépôt indiqué par GitHub : 6 décembre 2026).
HEAD cible avant rapport : `636d8e1a3c42fde0f4e85ba4df8e323520174d43`.
Comparaison statique de fichiers ; aucun merge, aucun build/test/Actions/APK.

## Lot 230 — tableau de bord
**ÉTAT : ÉQUIVALENT NATIF PRÉSENT, PARITÉ VISUELLE NON VALIDÉE.**

Ancien : `src/components/DashboardView.tsx` (React) avec sélecteur de langue, indicateurs héros/ressources/historique, panneau de permissions capture, raccourcis et meilleurs héros.
Cible : `android/.../ui/DashboardScreen.kt) avec compteurs héros/robots/ressources/captures, raccourcis Héros/Robots/Ressources/Codes/Idées/Paramètres et gestion des permissions capture.

**À FAIRE :** comparer les parcours et les informations visibles, pas seulement la présence de l'écran. Vérifier grands écrans/tablette, ordre des raccourcis, profil actif, statistiques et accès aux fonctions de capture.

## Lot 231 — héros et édition manuelle
**ÉTAT : ÉQUIVALENT FONCTIONNEL REPÉRÉ, VALIDATION UTILISATEUR À FAIRE.**

Ancien : `src/components/HeroesView.tsx) comprend catalogue, détails enrichis, édition manuelle du nom/niveau/étoiles/puissance/rôle/compétences.
Cible : `HeroesScreen.kt) comprend catalogue, détails, état d'édition et confirmation explicite de vérification des données. Les tests de protection de mise à jour des héros existent dans l'arbre cible.

**À FAIRE :** comparer les champs réellement sauvegardés, la gestion des incertitudes, les héros non possédés et la continuité multi-profils. Tests présents ≠ tests exécutés.

## Lot 232 — ressources, progression et routines
**ÉTAT : FONCTIONS PRINCIPALES PRÉSENTES ; MODÈLE DE ROUTINES À CORRIGER/CLARIFIER.**

Ancien : `ResourcesPowerView.tsx` rassemble inventaire, calculateur et `OfflineRoutineView.tsx`. L'ancienne routine utilise un stockage local unique.
Cible : `ResourcesScreen.kt` rassemble inventaire, calculs, SvS, objectifs et routines ; le stockage des routines est actuellement global local et le ZIP embarque un snapshot global (constat lots 225–229).

**À FAIRE :** vérifier icônes et noms de ressources, calculs, progression par profil, checklist SvS et objectifs. Décider si les routines sont communes ou par profil avant migration.

## Lot 233 — Robots, Codes, Idées, Alliance et Paramètres
**ÉTAT : FONCTIONS CIBLES IDENTIFIÉES ; COMPARAISON ANCIENNE LIMITÉE.**

- Aucun composant dédié `RobotsView` n'a été repéré dans l'arbre historique consulté ; la cible possède `RobotsScreen.kt` avec ajout, édition, compétences et incertitudes. C'est une fonction cible nouvelle, pas une restauration à comparer pixel par pixel.
- La cible contient `GiftCodeRepository.kt), des migrations et composants de traduction d'idées, et des raccourcis Dashboard Codes/Idées. Le dépôt historique consulté ne montre pas de composants Codes/Idées dédiés.
- La cible contient `AllianceScreenRestored.kt) ; aucun écran Alliance correspondant n'a été trouvé dans les composants web historiques examinés.
- La cible possède `SettingsScreen.kt) pour langue, compte cloud, sauvegarde, boutique et permissions.
- **Déconnexion : absente de l'interface Settings examinée.** `SettingsScreenExtracted` n'expose aucun callback de déconnexion et ne rend aucun bouton de logout. L'import `Logout` est présent mais inutilisé dans ce fichier.

**À FAIRE :** confirmer les destinations réelles Codes/Idées dans la navigation globale, ajouter/relier la déconnexion sûre si elle manque dans toute l'application, puis vérifier l'état des onglets et la conservation des données après déconnexion.

## Lot 234 — langues, icône et aide contextuelle
**ÉTAT : PARTIEL / À INVENTORIER.**

- Le sélecteur de langue de `SettingsScreen.kt` parcourt `AppLanguage.entries` ; le modèle courant observé contient FR/EN/DE/TR/RU/ZH. IT/JA/KO restent absents de l'interface principale.
- `SeasonalLauncherIcon.kt` existe dans la cible ; test unitaire présent mais non exécuté.
- Les écrans présentent certains textes explicatifs, mais un bouton d'information systématique sur chaque fonction n'est pas démontré.
- Le dépôt historique comporte `translations.ts` ; la comparaison exhaustive de chaque libellé et langue reste à faire.

**À FAIRE :** matrice de chaînes FR/EN/DE/TR/RU/ZH/IT/JA/KO, labels et textes de secours ; vérifier que l'icône saisonnière ne modifie pas le package ni les données. Ne pas ajouter l'espagnol sans décision explicite.

## Conclusion de comparaison
Le noyau Dashboard/Héros/Ressources existe dans les deux architectures, avec portage natif Android côté cible. Robots, Codes, Idées, Alliance et sauvegarde multi-profils sont des extensions ou parcours cibles. La déconnexion manque dans le Settings examiné. La parité complète reste **non validée** ; aucun composant ancien n'a été fusionné.

## Prochaine vague
- 235–239 : OCR robots — schéma, source d'images, corpus anonymisé et seuils d'incertitude.
- 240–244 : Coach Cage/Tumulte — entrées réelles, héros possédés, compétences et rapports de combat.
- 245–249 : ressources/progression — couverture du catalogue, provenance des coûts et interface des données incertaines.

Aucun code applicatif modifié, aucun secret/donnée joueur touché, aucun test/build/Actions/APK. `main` intacte. Lots K et N réservés à la fin.
