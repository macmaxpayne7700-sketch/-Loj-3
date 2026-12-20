# Audit parallèle — lots 3653–3672

## Correctif : limites de décodage des captures

Fichier concerné : `ScreenshotBitmapDecoder.kt`.

### Défaut confirmé
Le calcul du facteur d'échantillonnage utilisait une division entière arrondie vers le bas (`width / sample`, `height / sample`). Le bitmap décodé peut avoir des dimensions arrondies vers le haut. À proximité d'une limite, le calcul pouvait donc sous-estimer une dimension décodée et autoriser un dépassement de la limite de 4 096 pixels par côté ou du plafond de pixels.

### Correction
- Calcul des dimensions échantillonnées par division entière arrondie vers le haut.
- Vérification du plafond de pixels par division, sans multiplication intermédiaire susceptible de déborder.
- Conservation de l'échantillonnage par puissances de deux et des limites configurées.
- Aucun changement au flux d'import, à l'URI source ou aux données de capture.

### Non-régression ajoutée
- Dimensions juste au-dessus du seuil (8 193 pixels) : facteur d'échantillonnage renforcé.
- Contrôle du plafond total avec dimensions arrondies vers le haut.
- Vérification des dimensions et pixels des cas panoramiques et surdimensionnés.

Les tests sont écrits mais non exécutés conformément à la consigne de différer la validation globale.

## État
Correctif et tests enregistrés sur `android/rebuild-from-main`. Les fichiers ont été relus après enregistrement.

Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucune donnée utilisateur, capture réelle, profil, compte, session, jeton ou donnée Supabase modifié ou supprimé. `main` et les branches historiques restent intactes.
