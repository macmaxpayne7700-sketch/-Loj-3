# Groupe 2813–2832 — cohérence régionale du Coach de progression

Branche : `android/rebuild-from-main`

## Corrections

- Les valeurs de ressources et de coûts sont formatées selon la langue de l'application : français, anglais, allemand, turc, russe, chinois simplifié ou italien.
- La fonction de formatage utilise une locale explicite correspondant au choix de langue, au lieu de la locale système du téléphone.
- Le message de repli en cas d'échec du chargement, auparavant toujours en français, est désormais traduit dans les sept langues. Le détail brut de l'exception n'est plus exposé dans ce message d'interface.
- Aucun calcul de progression, coût ou prérequis n'a été modifié.

## Tests ajoutés

- Vérification du formatage des nombres pour les sept locales, avec comparaison à `NumberFormat` de chaque locale.
- Vérification que le message d'échec de chargement est disponible dans les sept langues.
- Tests écrits mais non exécutés. Aucun build, compilation, lint, GitHub Actions ou APK lancé.

## Données et périmètre

Aucune donnée de profil, capture, compte, session ou donnée Supabase modifiée. Travail limité à `android/rebuild-from-main` ; `main` inchangée.
