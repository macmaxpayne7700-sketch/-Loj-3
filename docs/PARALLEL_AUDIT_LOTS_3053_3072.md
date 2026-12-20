# Groupe 3053–3072 — classification cohérente des conflits cloud au premier plan

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Constat

Le Worker des profils secondaires utilisait `isCloudSyncConflict(Throwable)`, avec parcours borné des causes. La sauvegarde automatique du profil actif dans `LandsOfJailApp.kt` utilisait encore une détection locale limitée aux messages « conflict », « concurrent » et « conflit ». Elle pouvait donc enregistrer un changement de compte, ou un conflit enveloppé, sous un statut différent de celui du Worker.

## Correction

- Remplacement de la détection locale par l'appel au résolveur partagé `isCloudSyncConflict(failure)`.
- Conservation de la classification des erreurs transitoires par `isRetryableCloudSyncFailure`.
- Ajout d'un test structurel qui vérifie le recours au résolveur partagé et l'absence de l'ancien filtre local.
- Mise à jour de `docs/CLOUD_BACKUP_AUDIT.md`.

## Validation différée

Le test a été ajouté mais n'a pas été exécuté, conformément à la consigne de différer les validations globales. Aucun build, compilation, lint, workflow GitHub Actions ou APK n'a été lancé.

## Protection des données et périmètre

Aucune donnée de profil, capture, compte, session ou donnée distante Supabase n'a été modifiée. Aucun protocole réseau, génération d'outbox ou accusé de réception n'a été changé. `main` et les branches historiques restent intactes.

## Chantier restant identifié

Le transfert du profil actif vers l'outbox durable puis son traitement par le Worker n'est pas inclus dans ce groupe. Le test existant documente encore le maintien temporaire du chemin direct comme single-writer ; ce raccordement devra être conçu et validé séparément pour éviter les doubles envois et les régressions de compare-and-swap.
