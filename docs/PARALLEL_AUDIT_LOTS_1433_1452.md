# Audit parallèle — lots 1433 à 1452

## Réalisations

- Les cartes « Accès rapide » conservent leur rôle de bouton et leur action, mais regroupent maintenant leur titre et leur description dans une seule annonce d'accessibilité. Le lecteur d'écran présente ainsi chaque raccourci comme une action cohérente, sans fragmenter ses textes.
- L'illustration de la prison dans la bannière inférieure est désormais décorative pour les technologies d'assistance (`contentDescription = null`). Le titre de la bannière reste le repère accessible et évite une annonce redondante de l'image.
- Aucun changement aux destinations des raccourcis, au nom dynamique du Coach (toujours fondé sur l'alliance du profil actif), au loup, aux couleurs saisonnières, à la mise en page responsive ou à la bannière prison.

## Contrôles et limites

- Modifications effectuées sur `android/rebuild-from-main`.
- Tests automatisés, compilation, Lint et APK non exécutés conformément à la consigne de regrouper la validation globale à la fin.
- Aucune GitHub Action ni compilation APK déclenchée.
- La branche `main` reste inchangée.
