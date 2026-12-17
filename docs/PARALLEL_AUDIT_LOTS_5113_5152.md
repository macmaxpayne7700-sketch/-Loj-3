# Groupe 5113–5152 — cohérence des profils cloud, suppressions et reprise

## Périmètre relu
- `CloudProfileSyncStatusStore.kt`
- `ProfileOwnershipStore.kt` et `ProfileOwnershipRegistry.kt`
- `ProfileOwnershipAdoption.kt`
- `CloudProfileAutoSyncWorker.kt`
- `CloudPlayerProfileBackupCard.kt`
- `SupabaseAuthRepository.kt`
- parcours de création, restauration et gestion des profils dans `LandsOfJailApp.kt`

## Résultats

### Protections confirmées
1. Les statuts de synchronisation sont isolés par identifiant de profil **et** UUID du compte. Les anciennes clés sans portée compte ne sont migrées que si leur compte embarqué correspond à la session.
2. Les marqueurs de propriété distinguent profils invités, anciens profils non revendiqués et profils rattachés à un compte. Le worker n'envoie que les profils explicitement détenus par le compte courant.
3. L'adoption d'un profil ancien exige une sauvegarde ZIP vérifiée, une confirmation explicite et une empreinte identique du profil au moment de la validation. Le changement de session pendant la sélection est recontrôlé dans la section protégée.
4. Le worker WorkManager transporte seulement l'UUID du compte, revérifie la session avant chaque envoi et n'adopte pas de profil automatiquement.
5. Les interruptions réseau laissent le statut en attente et WorkManager peut reprendre avec une contrainte réseau. Les statuts SYNCING/QUEUED abandonnés sont récupérables par le mécanisme de ré-enqueue déjà ajouté.
6. La dernière révision distante acquittée est conservée pendant les transitions QUEUED/SYNCING/ERROR/CONFLICT. Elle n'est remplacée qu'après un envoi confirmé ou une restauration cloud explicite.
7. Si la ligne cloud est absente alors qu'une révision locale existe, le contrôle de révision refuse la création : cela évite qu'un appareil recrée implicitement une ligne supprimée ou écrase une histoire cloud divergente.

### Point de produit / résolution restant ouvert
- Aucun endpoint de suppression de profil cloud n'a été trouvé dans le dépôt examiné. Le dépôt cloud indique explicitement que la synchronisation ne supprime pas les profils distants.
- Aucun parcours de suppression locale explicite n'a été identifié dans les écrans de gestion de profils examinés ; la création et le changement de profil sont présents.
- Si une ligne cloud est supprimée hors de l'application, l'appareil qui conserve un `remoteRevision` obtient un conflit et ne peut pas recréer automatiquement la ligne. C'est le comportement sûr, mais l'interface présente seulement « Conflit à résoudre » et ne fournit pas encore de procédure guidée de réconciliation pour le cas précis « ligne distante absente ».
- Si un statut local est perdu (réinstallation ou nouvel appareil), un profil cloud déjà existant sans révision acquittée locale est également traité comme conflit. C'est volontairement conservateur ; l'utilisateur doit passer par la restauration/reconciliation plutôt que d'adopter une révision en arrière-plan.
- La suppression distante, si elle devient une fonction produit, devra être conçue comme une opération explicite et authentifiée avec confirmation, contrôle de propriété, gestion des workers en cours et politique de conservation. Ne pas ajouter un DELETE isolé côté Android.

### Limite distincte déjà documentée
Le risque d'un ancien snapshot envoyé après une restauration ZIP nécessite le fencing serveur atomique. Il reste ouvert et est documenté dans les groupes 4373–4452 et 5033–5072 ; ce groupe ne prétend pas le résoudre.

## Décision
Audit **rapport seulement** : aucune correction Kotlin ou SQL isolée n'est sûre ou nécessaire pour les constats de ce groupe. Les mécanismes existants refusent les écritures divergentes ; la lacune restante relève d'un parcours explicite de résolution et, éventuellement, d'une future fonctionnalité de suppression cloud.

## Vérifications
- Sources relues sur `android/rebuild-from-main`.
- Aucun test exécuté ou lancé.
- Aucun lint, compilation, build, APK ou workflow GitHub Actions lancé.
- Aucune migration, requête d'écriture ou modification de données Supabase.
- `main` n'a pas été modifiée.
