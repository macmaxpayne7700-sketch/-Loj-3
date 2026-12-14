# Lot 377 — Limite mémoire avant capture d'écran

## Défaut observé

Le service de capture créait un `ImageReader` à la résolution native de l'écran, puis des bitmaps et un tampon JPEG. Aucune borne explicite sur le nombre de pixels n'était vérifiée avant l'allocation des buffers natifs. Sur un écran très haute résolution ou un appareil disposant de peu de mémoire, cette séquence pouvait provoquer une pression mémoire importante voire un arrêt du processus.

## Correction

- Vérification des dimensions avant la création de l'`ImageReader`.
- Refus des dimensions nulles/négatives, des limites invalides et des résolutions dépassant 12 millions de pixels.
- Si la limite est dépassée, la capture est interrompue proprement : projection libérée, minuterie annulée, message utilisateur affiché et service ramené à son état précédent.
- Aucune image partielle n'est publiée dans la file de captures.

## Tests ajoutés

- Résolution exactement à la limite acceptée.
- Résolution juste au-dessus refusée.
- Dimensions invalides, limite nulle et valeurs maximales refusées.

## Limites de validation

Tests ajoutés mais non exécutés. Aucun build, lint, GitHub Actions, APK ou changement Supabase lancé. La limite devra être confrontée aux résolutions réelles des téléphones et tablettes lors des essais physiques.

## Complément — tampon de lignes ImageReader

Le contrôle couvre également la largeur réelle du bitmap temporaire, qui peut dépasser la largeur visible à cause du padding de chaque ligne. Les valeurs `pixelStride` / `rowStride` incohérentes sont rejetées avant allocation. Les tests couvrent les lignes valides, le padding et le dépassement de la limite après padding.
