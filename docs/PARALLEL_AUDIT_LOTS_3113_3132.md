# Groupe 3113–3132 — reprises HTTP temporaires du Coach cloud

Date : 16/12/2026
Branche : android/rebuild-from-main
Registre maître : https://github.com/macmaxpayne7700-sketch/-Loj-3/issues/5

## Défaut constaté

La synchronisation cloud d'un profil lit d'abord la révision distante puis effectue une écriture compare-and-swap. Les erreurs HTTP passaient par extractApiError(body, code), qui pouvait ne renvoyer que le message métier du serveur. Le code HTTP était alors perdu et le Worker ne pouvait pas reconnaître certaines erreurs temporaires, notamment une limitation de débit HTTP 429.

## Correctif appliqué

- Les deux chemins HTTP de syncGameAccountProfile() préservent maintenant le code dans le message : HTTP <code>: <message serveur>.
- La politique isRetryableCloudSyncFailure() reconnaît HTTP 408 (timeout), 425 (too early), 429 (rate limit) et les réponses 5xx.
- Les erreurs 400 et 409 génériques ne sont pas déclarées réessayables.
- La classification des conflits s'exécute avant celle des erreurs réseau : conflits de révision, écritures concurrentes et changements de compte restent bloquants, y compris encapsulés.

## Fichiers modifiés

- android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt
- android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt
- android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt
- docs/CLOUD_BACKUP_AUDIT.md

## Tests ajoutés / renforcés

- HTTP 408, 425, 429 et 503 : reprise attendue.
- HTTP 400 et 409 génériques : pas de reprise.
- Contrôle structurel des deux chemins HTTP de syncGameAccountProfile() pour vérifier la conservation du code.

Les tests sont écrits mais NON EXÉCUTÉS, conformément au gel des validations jusqu'au chantier K.

## Limites et sécurité

Aucune modification du payload, du mécanisme CAS, de l'ownership ou des sessions. Aucun profil, archive, capture, compte, jeton ou donnée Supabase modifié ou supprimé. L'outbox durable n'est pas raccordée au profil actif dans ce groupe. Aucun build, compilation, lint, test global, workflow Actions ou APK lancé. La branche main reste intacte.
