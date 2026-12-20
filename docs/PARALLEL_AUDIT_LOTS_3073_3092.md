# Groupe 3073–3092 — conservation des conflits d'écriture concurrente

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Défaut évité

Le groupe précédent a unifié le parcours de sauvegarde du profil actif sur `isCloudSyncConflict(Throwable)`. L'ancien filtre local reconnaissait le terme anglais `concurrent`, mais le résolveur partagé ne le contenait pas. Cette différence aurait pu faire perdre le statut `CONFLICT` pour certaines erreurs de mise à jour concurrente.

## Correction

- Ajout de `concurrent` à la détection commune des conflits.
- Conservation du parcours borné des causes d'exception (huit niveaux maximum).
- Test de régression d'un conflit concurrent enveloppé dans une `IOException`, vérifiant qu'il n'est pas réessayé.
- Mise à jour de `docs/CLOUD_BACKUP_AUDIT.md`.

## Validation différée

Test ajouté, non exécuté. Aucun build, compilation, lint, GitHub Actions ou APK lancé.

## Données et périmètre

Aucune donnée joueur, profil, capture, compte, session ou donnée Supabase modifiée. Aucun changement de protocole réseau ni d'écriture cloud. `main` reste intacte.
