# Lot 390 — durabilité des captures et reprise après arrêt

Date : 14 décembre 2026  
Branche : `android/rebuild-from-main`  
Base auditée : `4c46a48f00e963f6f4814d2a57e0ecf35228db9a`

## Périmètre vérifié

- `GameForegroundMonitorService.kt` : encodage JPEG, fichier privé, publication de la capture et arrêt sur erreur.
- `ScreenCaptureConsentActivity.kt` : publication en mémoire et suppression contrôlée de la source.
- `CaptureInboxQuarantine.kt` et `CaptureInboxValueParser.kt` : inbox persistée et quarantaine.
- `CaptureTempFileCleanup.kt` : nettoyage des écritures temporaires.
- `OrphanedCaptureSourceCleanup.kt` et `OrphanedAnalysisCaptureCleanup.kt` : récupération des fichiers orphelins.
- Tests existants de file persistée, corruption, interruption et nettoyage ; ils ont été lus mais non exécutés.

## Séquence de durabilité confirmée

1. Le JPEG est écrit dans un fichier temporaire privé `capture_*.tmp`.
2. Le flux est synchronisé sur disque (`fd.sync()`), la longueur est contrôlée, puis le fichier est renommé en `capture_<temps>_<nano>.jpg`. Le JPEG final n'est donc pas exposé à moitié écrit.
3. Sous `BackupStorageCoordinator.withExclusive`, le service lit l'inbox courante, préserve toute valeur corrompue avant remplacement, fusionne les URI en attente et valide la nouvelle inbox par `commit()`.
4. Seulement après le commit, la capture est publiée dans le `StateFlow` en mémoire.
5. En cas d'échec avant le commit, le fichier source est supprimé ; après le commit, il est conservé pour la reprise.
6. La source MediaProjection n'est supprimée qu'après copie durable dans la file d'analyse ; un échec de staging la conserve pour une nouvelle tentative.

## Protections de récupération

- Les fichiers temporaires anciens sont nettoyés uniquement dans le dossier canonique `filesDir/captures`, après 24 h, avec un nom `capture_*.tmp`.
- Les JPEG finalisés non référencés ne sont récupérés qu'après 24 h et avec le motif de nom attendu.
- Si une inbox est corrompue, si une URI sort du dossier privé, ou si une référence de profil/file ne peut pas être décodée, le nettoyage s'arrête sans supprimer de fichier.
- Les éléments d'analyse interrompus sont rechargés en état `waiting` ; fichiers absents, vides, trop volumineux, doublons et statuts inconnus sont mis en quarantaine plutôt que repris silencieusement.

## Verdict

Aucun défaut certain de perte de capture n'a été démontré dans la séquence examinée. Les fenêtres d'arrêt sont couvertes par une source temporaire, une inbox persistée et des routines de récupération prudentes. Pas de modification Kotlin justifiée pour ce lot.

## Scénarios appareil à garder pour le lot K

- Tuer le processus après synchronisation du JPEG mais avant commit de l'inbox : vérifier la récupération du JPEG orphelin après le délai prévu, sans suppression prématurée.
- Tuer le processus après commit inbox mais avant publication StateFlow : vérifier que l'inbox recharge la capture.
- Tuer le processus pendant la copie vers `analysis-captures` : vérifier que la source reste disponible si la copie n'est pas durable.
- Tuer le processus après commit de la file d'analyse mais avant suppression de la source : vérifier que la file reste récupérable et que le nettoyage finit par éliminer le doublon ancien.
- Simuler un stockage plein/échec de commit : vérifier que le JPEG source n'est pas supprimé avant qu'une inbox durable existe.

## État

Audit statique documenté. Aucun code modifié. Aucun test, lint, build Gradle, workflow Actions ou APK exécuté. Aucun changement Supabase. Données locales du téléphone non touchées.
