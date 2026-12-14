# Lot 378 — Résilience UsageStats aux corrections d'horloge

## Défaut observé

Le détecteur conservait le timestamp du dernier appel à `UsageStatsManager.queryEvents`. Si l'heure système reculait (synchronisation réseau, réglage manuel ou correction opérateur), la borne de départ pouvait se retrouver postérieure à la borne de fin. Cela pouvait produire une fenêtre de requête incohérente et laisser l'état de premier plan basé sur des événements antérieurs à la correction.

## Correction

- Détecte le recul ou l'égalité de l'horloge par rapport au dernier curseur.
- Réinitialise le curseur et le réducteur d'événements avant une nouvelle lecture.
- Construit une fenêtre strictement ordonnée avec une borne de départ non négative.
- Protège les soustractions contre les fenêtres démesurées et garantit `startTime < endTime`.
- Si l'heure système n'est pas exploitable, aucune requête n'est lancée.

## Tests ajoutés

- Fenêtre avec chevauchement normal.
- Recul d'horloge : reprise depuis une fenêtre récente plutôt que l'ancien curseur.
- Fenêtre de durée extrême sans débordement.
- Timestamp système nul refusé.

## Validation

Tests ajoutés mais non exécutés. Aucun build, lint, GitHub Actions, APK ou changement Supabase lancé.
