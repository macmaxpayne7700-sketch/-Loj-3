# Lot 376 — Protection contre le débordement des échéances de routines

## Défaut corrigé

Le démarrage d'une routine calculait son échéance par addition directe de l'heure courante et de la durée. Une valeur d'horloge proche de la limite de `Long` pouvait provoquer un débordement et produire une échéance négative ou incohérente.

## Changement

- Refuse de démarrer les routines si l'horloge fournie est négative.
- Vérifie que la durée est dans la plage autorisée.
- Utilise `Math.multiplyExact` et `Math.addExact` pour détecter les débordements.
- En cas d'entrée impossible, conserve la routine sans lui attribuer une échéance artificielle.
- Les routines déjà actives, échues ou en pause restent inchangées.

## Tests ajoutés

- Horloge proche de `Long.MAX_VALUE` : aucune échéance débordée n'est créée.
- Horloge négative : aucun timer ne démarre.
- Le test existant continue de couvrir le démarrage normal et la préservation des timers actifs.

## Validation

Tests ajoutés mais non exécutés. Aucun build, lint, GitHub Actions, APK ou changement Supabase lancé.
