# Audit parallèle — lots 1533–1552

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Réalisation

- **Lots 1533–1538 — Accessibilité des raccourcis :** normalisation des libellés accessibles des cartes du tableau de bord. Les espaces multiples, tabulations et retours à la ligne issus des textes localisés sont ramenés à un espacement lisible pour TalkBack.
- **Lots 1539–1543 — Cas limites :** conservation d'un libellé propre si le titre ou la description est vide ; aucune ponctuation parasite n'est ajoutée.
- **Lots 1544–1547 — Tests ciblés ajoutés :** ajout d'un test couvrant les espaces répétés, tabulations et retours à la ligne. Le fichier contient désormais quatre tests.
- **Lots 1548–1552 — Contrôles de cohérence :** vérification statique des raccourcis du tableau de bord, de leurs descriptions en sept langues (FR, EN, DE, TR, RU, ZH, IT), des colonnes adaptatives téléphone/tablette, du titre du Coach dérivé de l'alliance active, et du titre de bannière localisé.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardShortcutAccessibility.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardShortcutAccessibilityTest.kt`

## Garde-fous respectés

- Aucun nom d'alliance n'est codé en dur dans le titre du Coach.
- L'italien reste inclus ; aucune langue existante n'a été retirée.
- Aucun profil, compte, capture ou fichier de sauvegarde utilisateur n'a été modifié.
- Aucune modification Supabase / SQL / RLS.
- Aucun build, test global, lint, APK ou workflow Actions n'a été lancé. Les tests ajoutés restent à exécuter lors de la validation finale.
- La branche `main` reste inchangée.

## Résultat

Amélioration ciblée de la lecture des raccourcis par les lecteurs d'écran, avec couverture de test ajoutée. Les vérifications de rendu réel et de comportement sur appareil restent à faire lors de la phase finale de validation.
