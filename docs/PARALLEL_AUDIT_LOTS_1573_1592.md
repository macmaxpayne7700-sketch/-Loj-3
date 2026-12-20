# Audit parallèle — lots 1573–1592

Date : 15 décembre 2026  
Branche : `android/rebuild-from-main`

## Résultat

Correction ciblée de l'accessibilité des cartes de statistiques du tableau de bord. Le libellé TalkBack est maintenant construit par une fonction dédiée qui normalise les espaces du titre et de la valeur, conserve le titre localisé déjà fourni par l'interface et évite les séparateurs orphelins si l'une des deux parties est vide.

Fichiers modifiés :
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardShortcutAccessibility.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardShortcutAccessibilityTest.kt`

Trois tests supplémentaires couvrent le libellé des statistiques, la normalisation des espaces et les champs vides. Les tests ne sont pas exécutés à ce stade, conformément à la consigne de différer la validation globale et la génération APK jusqu'à la fin des groupes.

## Contrôles effectués pour les 20 lots

1. Vérification du HEAD de la branche de travail.
2. Vérification du HEAD de `main`.
3. Vérification que `main` n'a pas bougé.
4. Inspection de l'en-tête du tableau de bord.
5. Contrôle du nom dynamique du Coach à partir de l'alliance active.
6. Contrôle de l'absence de nom d'alliance codé en dur dans le titre du Coach.
7. Contrôle des sept langues déclarées.
8. Contrôle des libellés de statistiques traduits.
9. Contrôle de l'annonce TalkBack des cartes de statistiques.
10. Ajout du constructeur de libellé accessible des statistiques.
11. Normalisation des espaces multiples et retours à la ligne.
12. Gestion des titres ou valeurs vides.
13. Branchement du constructeur sur les cartes de statistiques.
14. Ajout de tests sur le format du libellé.
15. Ajout de tests sur les espaces.
16. Ajout de tests sur les champs vides.
17. Contrôle des libellés accessibles des raccourcis.
18. Contrôle des titres de bannière localisés.
19. Contrôle du mapping des quatre icônes saisonnières.
20. Contrôle du manifeste : quatre alias de lancement et icône de prison/loup conservées.

## État des validations

- Tests unitaires : ajoutés, non exécutés.
- Build, Lint, tests globaux et APK : non lancés.
- Actions GitHub : non déclenchées volontairement.
- Données utilisateur, profils, sauvegardes et Supabase : non modifiés.
- Branche `main` : inchangée.

## Suite

Groupe suivant : lots 1593–1612. La validation globale et la génération APK restent différées jusqu'à la fin des chantiers.
