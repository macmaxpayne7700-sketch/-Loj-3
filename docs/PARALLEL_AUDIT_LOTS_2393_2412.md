# Groupe 2393–2412 — accessibilité du tableau de bord

## Périmètre
Travail ciblé sur la lecture des statistiques et raccourcis du tableau de bord par les lecteurs d’écran.

## Modifications
- `DashboardShortcutAccessibility.kt` : centralisation de la normalisation des libellés accessibles.
- Les espaces ordinaires, insécables, fines/typographiques et idéographiques sont maintenant regroupés en un seul espace.
- Les espaces de début et de fin sont supprimés sans ajouter de ponctuation parasite.
- Les libellés des raccourcis et des statistiques utilisent désormais le même traitement.
- `DashboardShortcutAccessibilityTest.kt` : ajout de tests pour les espaces Unicode dans des libellés chinois et des valeurs numériques.

## Validation
- Tests unitaires ajoutés, **non exécutés** conformément à la consigne de différer la validation globale.
- Aucun build, lint, workflow Actions ou APK lancé.
- Aucune donnée utilisateur, sauvegarde ou donnée Supabase modifiée.

## État
Groupe documenté sur `android/rebuild-from-main`. La vérification visuelle sur appareil et la validation complète restent à faire lors de la phase finale.
