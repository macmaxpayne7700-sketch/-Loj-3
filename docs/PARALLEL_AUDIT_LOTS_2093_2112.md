# Groupe 2093–2112 — raccordement sécurisé de l'outbox

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Objectif
Préparer le raccordement de l'outbox persistante à l'autosave actif et à WorkManager, sans introduire deux écrivains réseau concurrents ni risque de rejouer un snapshot déjà accepté.

## Vérifications du code existant
- `CloudProfilePendingSnapshotStore` : stockage atomique privé, génération persistante par compte/profil, validation JSON et taille, lecture et suppression conditionnelle à la génération.
- `LandsOfJailApp` : l'autosave Compose sauvegarde localement puis envoie encore directement le profil actif à Supabase après un délai de 900 ms.
- `CloudProfileAutoSyncWorker` : relit les profils secondaires depuis les préférences, exclut le profil actif et ne consomme pas l'outbox.
- Le Worker et le flux Compose s'appuient sur le contrôle de session et le compare-and-swap Supabase ; ces protections doivent rester communes.

## Décision
Aucune bascule runtime n'est faite dans ce groupe. Connecter le Worker à l'outbox sans retirer l'envoi direct Compose et sans acquittement durable pourrait créer deux appels réseau concurrents ou rejouer un snapshot déjà synchronisé. La génération seule n'est pas une preuve d'acquittement distant.

## Contrat de raccordement
1. Compose écrit un snapshot cloud immuable seulement après le commit local, épinglé à l'UUID du compte et à l'ID du profil.
2. Après activation, Compose n'effectue plus d'appel réseau direct pour le profil concerné ; il programme le Worker.
3. Un seul Worker par compte relit le snapshot, revérifie session et ownership, puis utilise le CAS Supabase.
4. Le payload est validé, inférieur ou égal à 750 000 octets, sans secrets ni URI d'image locale.
5. L'acquittement durable doit être idempotent : génération acquittée enregistrée avant nettoyage ; aucun replay après arrêt brutal.
6. Acquitter une ancienne génération ne peut jamais supprimer un snapshot plus récent.
7. Les conflits CAS et changements de compte sont terminaux ; seules les erreurs réseau transitoires sont réessayables.
8. Les profils invités et historiques non adoptés restent exclus.

## Lots parallèles
- 2093–2096 : cartographie des producteurs et consommateurs.
- 2097–2100 : session, compte et ownership.
- 2101–2104 : génération, CAS et acquittement.
- 2105–2108 : interruption, reprise et idempotence.
- 2109–2112 : critères de tests et plan de bascule.

## État
- Audit et contrat documentés.
- Raccordement effectif **non réalisé**.
- Aucun changement runtime, aucune donnée joueur/session/Supabase modifiée.
- Tests, build, lint, Actions et APK non exécutés.
- `main` non modifiée.
