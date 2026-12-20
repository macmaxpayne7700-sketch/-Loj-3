# Lot 380 — démarrage du service de capture sans résultat de consentement

## Défaut constaté
Le chemin `ACTION_CAPTURE_WITH_PROJECTION` est lancé avec `startForegroundService()`. Si le code de résultat n'est pas `RESULT_OK`, ou si l'intent MediaProjection est absent, l'ancien chemin retournait sans appeler `startForeground()` et sans arrêter un service nouvellement créé. Android peut alors terminer le processus avec `ForegroundServiceDidNotStartInTimeException`.

## Correction
Quand aucune surveillance n'est déjà active, le service remet son état de capture à zéro et appelle `stopSelf(startId)` pour fermer proprement cette demande ponctuelle invalide ou annulée. Si la surveillance était déjà active, elle reste au premier plan et continue normalement.

## Vérifications
- Contrôle statique du chemin `ACTION_CAPTURE_WITH_PROJECTION`.
- Aucun test, lint, build Gradle, workflow Actions ou APK lancé.
- Aucun changement Supabase.
- Branche `main` laissée intacte.
