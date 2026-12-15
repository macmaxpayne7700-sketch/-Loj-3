# Audit parallèle — lots 1753 à 1772

## Objectif
Fiabiliser les actions principales de capture du tableau de bord sur les téléphones étroits, sans modifier les traitements de capture ni les autorisations.

## Modifications
- Sous 420 dp, les actions de surveillance (démarrer/arrêter) occupent toute la largeur disponible.
- Sous 420 dp, « Analyser l'écran » et « Importer une image » sont empilés verticalement et occupent toute la largeur.
- À partir de 420 dp, les dispositions horizontales précédentes sont conservées.
- Les libellés existants sont réutilisés : aucune chaîne nouvelle, donc les sept langues (FR, EN, DE, TR, RU, ZH, IT) restent couvertes.
- Les callbacks et les conditions d'activation de la surveillance ne changent pas.

## Fichiers
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardLayoutTest.kt`

## Vérifications ajoutées
- Test du seuil responsive à 320, 360, 419, 420, 600 et 900 dp.
- Les tests ont été ajoutés mais ne sont pas exécutés, conformément à la consigne de différer la validation globale et la génération de l'APK.

## Hors périmètre
- Aucune modification de Supabase, des profils, des sauvegardes, des comptes ou des données distantes.
- Aucun build, test global, lint ou APK lancé.
- La branche `main` n'est pas modifiée.
