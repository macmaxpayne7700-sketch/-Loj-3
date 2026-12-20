# Lots 2213–2232 — invariants de sécurité avant migration du profil actif

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Périmètre : outbox cloud, autosave Compose et Worker WorkManager.

## Audit du flux actuel
- `LandsOfJailApp` sauvegarde localement le profil, enregistre `QUEUED`, attend 900 ms puis appelle directement `SupabaseAuthRepository.syncGameAccountProfile()` pour le profil actif.
- `CloudProfileAutoSyncWorker` filtre explicitement le profil actif (`profiles.filterNot { it.id == activeProfileId }`) et reconstruit les snapshots des seuls profils secondaires détenus par le compte.
- `CloudProfilePendingSnapshotStore` existe, mais aucun producteur Compose ne l'alimente et le Worker ne le consomme pas.

## Décision
Ne pas activer le Worker pour le profil actif à ce stade. Une activation sans retrait préalable de l'appel réseau Compose peut produire deux écrivains concurrents. Le CAS Supabase réduit les risques d'écrasement, mais ne remplace pas un transfert de propriété du consommateur ni un acquittement durable du snapshot exact.

## Modifications de ce groupe
- Ajout d'un contrôle source-level garantissant que `writeNext`, `write`, `read` et `acknowledgeIfGeneration` passent tous par `withStoreLock`.
- Ajout d'un garde-fou source-level confirmant que Compose reste l'écrivain actif, que le Worker l'exclut encore et que le Worker ne consomme pas l'outbox avant la bascule coordonnée.
- Renommage du test de fichier `.lock` pour refléter exactement ce qu'il vérifie : création et stabilité du fichier, pas la contention OS ni l'acquisition individuelle de chaque appel.

## Contrat exigé avant activation
1. Construire un payload cloud validé et immuable après le commit local, incluant le profil et sa progression Coach, sans credentials ni URI d'image locale.
2. Écrire dans l'outbox épinglée à l'UUID du compte et au profil, avec génération monotone.
3. Enregistrer durablement l'intention et programmer un travail unique pour le compte.
4. Désactiver l'appel réseau Compose du profil actif dans la même bascule logique avant d'autoriser le Worker à consommer cette outbox.
5. Le Worker revalide session, ownership et identité du snapshot juste avant l'appel CAS Supabase.
6. Après succès distant, acquitter exactement la génération envoyée ; un snapshot plus récent ne doit jamais être supprimé par l'acquittement ancien.
7. Un conflit de révision ou changement de compte ne doit jamais être rejoué automatiquement.
8. Un échec de persistance du statut après succès distant ne doit pas provoquer la réémission aveugle d'un ancien payload.

## Validation et limites
- Tests écrits, non exécutés.
- Aucun build, lint, workflow GitHub Actions ou APK.
- Aucun profil, compte, session, sauvegarde ou donnée Supabase modifié.
- `main` inchangée.
