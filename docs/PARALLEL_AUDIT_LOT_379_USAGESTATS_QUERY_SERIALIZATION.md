# Lot 379 — Sérialisation de l'horloge du détecteur UsageStats

## Défaut observé

Le timestamp de fin de requête était lu avant l'acquisition du verrou. Deux appels concurrents pouvaient donc capturer leurs heures dans l'ordre A puis B, mais acquérir le verrou dans l'ordre inverse. Le second appel à entrer pouvait alors présenter un timestamp antérieur au curseur du premier appel et déclencher à tort le chemin de correction d'horloge, effaçant l'état de détection.

## Correction

- Lecture de `System.currentTimeMillis()` à l'intérieur de `foregroundStateLock`.
- Le timestamp et le curseur sont désormais observés dans le même ordre de sérialisation que les requêtes `queryEvents`.
- La détection d'un véritable recul de l'horloge reste active.

## Vérification des tests

Le test de fenêtre a été rectifié pour distinguer :
- le chevauchement normal de 2 secondes ;
- l'égalité/recul du timestamp, qui repart d'une fenêtre récente ;
- les bornes extrêmes et l'horodatage nul.

Tests ajoutés/rectifiés mais non exécutés. Aucun build, lint, Actions, APK ou changement Supabase.
