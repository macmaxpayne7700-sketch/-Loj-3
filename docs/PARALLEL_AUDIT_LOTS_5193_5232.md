# Groupe 5193–5232 — contrat de reprise et convergence des sauvegardes cloud

## Périmètre relu
- `CloudProfilePendingSnapshotStore.kt`
- `CloudProfileAutoSyncWorker.kt`
- `CloudProfileSyncStatusStore.kt`
- `CloudPlayerProfileBackupCard.kt`
- `CloudProfilePendingSnapshotStoreTest.kt`
- `CloudProfileAutoSyncWorkerWiringTest.kt`

## Constat 1 — trois mécanismes de persistance non convergents
Le code expose trois mécanismes distincts :
1. l'outbox fichier, qui conserve un payload immuable indexé par profil, compte et génération ;
2. le statut SharedPreferences, qui conserve QUEUED/SYNCING/SYNCED/CONFLICT/ERROR et la dernière révision distante acquittée ;
3. WorkManager, qui ne transporte que l'identifiant du compte et reconstruit le payload au moment de l'exécution.

Le worker ne lit pas l'outbox et n'appelle ni `writeNext` ni `acknowledgeIfGeneration`. Le parcours manuel de `CloudPlayerProfileBackupCard` ne lit ni n'acquitte non plus l'outbox. Aucun raccordement de ce store n'est visible dans ces parcours.

## Constat 2 — les garanties locales de l'outbox sont solides mais isolées
Les tests existants couvrent notamment :
- survie à la recréation du store ;
- séparation profil/compte ;
- refus des générations périmées et des acquittements anciens ;
- ledger d'ACK durable et nettoyage après interruption ;
- sérialisation entre instances via verrou OS ;
- fermeture en cas de fichiers, compteurs ou enveloppes corrompus/surdimensionnés.

Ces tests valident le store en isolation. Ils ne valident pas le cycle intégré « sauvegarde locale -> outbox -> worker -> CAS distant -> persistance de la révision -> ACK de génération ».

## Constat 3 — le statut et le worker ont une reprise distincte du payload
Le statut conserve correctement la révision distante lors des transitions intermédiaires. Le worker écrit SYNCING avant le réseau, classe les conflits en terminaux et conserve la révision retournée après succès. Il vérifie le compte avant chaque profil et utilise un travail unique avec APPEND_OR_REPLACE.

Cependant, après interruption, le worker relit les profils et la progression locale sous le verrou puis envoie ces données après libération du verrou. Il peut donc envoyer un état local plus récent ou différent de celui qui avait été initialement marqué QUEUED. C'est une politique « latest state wins », pas une livraison exacte d'une génération d'outbox.

## Constat 4 — risque de concurrence entre manuel et worker
Les deux parcours appellent le même dépôt CAS et partagent le statut/révision distante, mais ils peuvent être déclenchés séparément. Le contrôle de révision distante protège contre l'écrasement d'une version cloud concurrente ; il ne rend pas les deux envois locaux mutuellement exclusifs et ne lie pas le payload à une génération durable. Une course peut donc devenir un conflit CAS plutôt qu'une fusion ou une coalescence déterministe.

## Décision
Rapport seulement, aucun patch dans ce groupe. Raccorder l'outbox sans fencing serveur atomique, ni contrat commun manuel/worker, créerait une fausse garantie de livraison et pourrait rejouer un snapshot antérieur à une restauration ZIP.

## Correctif d'architecture à prévoir
1. Définir une seule règle de coalescence (dernière génération non acquittée ou livraison stricte).
2. Écrire le payload validé dans l'outbox avant de marquer QUEUED.
3. Faire transporter au worker le compte, le profil et la génération, puis relire exactement cette génération.
4. Sérialiser aussi les producteurs manuels et automatiques selon un contrat commun.
5. Contrôler ownership/session et fencing serveur atomique au moment de l'écriture distante.
6. Persister la révision retournée, puis acquitter uniquement la génération envoyée.
7. Préserver les conflits et payloads non acquittés pour résolution/reprise explicite.
8. Ajouter des tests d'intégration de crash-window, course manuel/worker, coalescence et restauration ZIP avant de supprimer l'ancien chemin.

## Vérifications
- Sources relues sur `android/rebuild-from-main`.
- Tests de l'outbox existants relus, mais non exécutés.
- Aucun lint, build, compilation, APK ou workflow Actions lancé.
- Aucune migration, requête d'écriture ou modification de données Supabase.
- Aucun changement de code applicatif dans ce groupe.
- `main` laissée intacte.
