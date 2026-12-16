# Groupe 2933–2952 — localisation du tableau de bord

Branche de travail : `android/rebuild-from-main`

## Problème corrigé

Le helper `dashboardText` de `DashboardScreen.kt` acceptait une traduction italienne facultative et utilisait l'anglais comme valeur par défaut. Un futur appel sans texte italien pouvait donc introduire silencieusement une régression dans la septième langue.

## Changements réalisés

- Le paramètre `it` est désormais obligatoire.
- Le helper est déclaré `internal` afin de permettre un test direct du sélecteur de langue.
- Les 48 occurrences de `dashboardText` relevées dans le fichier ont été contrôlées : chacune fournit explicitement les sept traductions.
- Ajout du test `dashboardTextSelectsExplicitItalianTranslationInsteadOfEnglishFallback`, qui distingue la chaîne italienne de la chaîne anglaise.
- Ajout de `docs/DASHBOARD_LOCALIZATION_AUDIT.md`.

## État des vérifications

Test écrit, non exécuté. Aucun build, compilation, lint, workflow GitHub Actions ou APK lancé, conformément à la consigne de différer la validation globale jusqu'à la fin des groupes.

Aucune donnée utilisateur, profil, capture, compte, session ou donnée Supabase modifiée.

## Lots comptabilisés

2933–2952 (groupe de suivi de 20 lots ; les changements décrits ci-dessus constituent le correctif effectivement réalisé).
