# Groupe 3393–3412 — propagation des erreurs fatales du Worker cloud

Date : 16/12/2026
Branche : `android/rebuild-from-main`
Nature : correction applicative ciblée et tests de non-régression ajoutés. Groupe de durcissement, pas vingt modifications indépendantes.

## Inspection réelle

Fichier inspecté :
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`

Le bloc de traitement du Worker interceptait `Throwable`, ne relançait explicitement que la cancellation coroutine, puis transformait toute autre erreur en `Result.retry()` ou `Result.failure()`. Cela pouvait avaler des erreurs fatales de la JVM/processus (notamment `VirtualMachineError`, `ThreadDeath` et `LinkageError`) et les traiter comme une panne applicative ordinaire.

## Correction

- Ajout de `rethrowFatalCloudSyncFailure(error)`.
- Les erreurs `VirtualMachineError`, `ThreadDeath` et `LinkageError` sont désormais relancées.
- La cancellation coroutine reste relancée explicitement avant la classification.
- Les exceptions applicatives ordinaires restent soumises à la politique existante : retry uniquement pour les erreurs réseau transitoires reconnues, sinon échec.

## Tests de non-régression ajoutés — non exécutés

Nouveau fichier :
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerPolicyTest.kt`

Cas couverts :
- propagation de `OutOfMemoryError` ;
- propagation de `ThreadDeath` ;
- propagation de `LinkageError` ;
- une exception applicative ordinaire n'est pas requalifiée comme erreur fatale.

## Commits

- Code : `0eb32eac9b4cb3d4cdc143552b89e93f4edcc903`
- Test : `d616f67561dace91ef2fee9a1b184ecd45ee0a29`

## Limites et validation

- Les tests sont écrits mais non exécutés conformément à la consigne de différer la campagne globale.
- Aucun build, compilation, lint, APK ou workflow Actions lancé.
- Aucune donnée locale, capture, profil, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- `main` et les branches historiques restent intactes.
- La correction ne change pas la politique de retry réseau ni le contenu synchronisé.
