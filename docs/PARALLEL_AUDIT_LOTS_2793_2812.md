# Groupe 2793–2812 — localisation italienne de l'écran Coach tactique

Branche : android/rebuild-from-main

## Corrections

- Extraction d'un résolveur de libellés testable avec sept branches explicites : FR, EN, DE, TR, RU, ZH et IT.
- Correction de la référence italienne non définie dans le helper de traduction.
- Ajout d'une traduction italienne dédiée à chaque appel du helper sur l'écran : rôles, journal Gorilla, ratios, historique, confirmations, missions Tumulte, positions, capacité de marche, synthèse et sources.
- Aucun changement des règles de combat ou de calcul.

## Tests ajoutés / réparés

- Le test Trial Cage qui se trouvait après la fermeture de la classe est replacé dans la classe de test ; imports assertTrue/assertFalse ajoutés.
- Test de sélection des sept langues, dont la valeur italienne « Ruolo ».
- Tests écrits mais non exécutés. Aucun build, compilation, lint, workflow Actions ou APK lancé.

## Données et périmètre

Aucune donnée de joueur, profil, capture, compte, session ou Supabase modifiée. Travail limité à android/rebuild-from-main ; main inchangée.
