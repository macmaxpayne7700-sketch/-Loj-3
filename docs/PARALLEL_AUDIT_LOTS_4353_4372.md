# Lots 4353–4372 — synchronisation manuelle et révisions cloud

## Périmètre
Audit de la sauvegarde cloud manuelle, du contrat de révision introduit dans les lots 4333–4352, des statuts locaux et du transfert ZIP.

## Défaut corrigé
La sauvegarde cloud déclenchée manuellement depuis `CloudPlayerProfileBackupCard` appelait encore `syncGameAccountProfile` sans transmettre la dernière révision cloud acquittée. Elle contournait donc le nouveau contrat CAS appliqué au worker :
- avec une ligne cloud existante, la révision attendue était absente et l'envoi manuel échouait en conflit même si aucun autre appareil n'avait modifié le profil ;
- l'opération ne persistait pas la nouvelle révision renvoyée par Supabase ;
- le statut local n'était pas synchronisé avec le résultat de cet envoi manuel.

## Correction
Le chemin manuel applique désormais le même contrat que le worker :
1. vérification que le compte actif est toujours celui qui a initié le lot ;
2. lecture de `remoteRevision` depuis le statut local, sans adopter une révision distante non acquittée ;
3. écriture durable de l'état `SYNCING` avant la requête ;
4. transmission de `expectedRemoteUpdatedAt` au dépôt Supabase ;
5. classification des erreurs en `CONFLICT`, `QUEUED` ou `ERROR` ;
6. persistance de la révision exacte retournée par Supabase avec l'état `SYNCED` ;
7. en cas d'échec de persistance après envoi distant, arrêt explicite sans rejouer aveuglément l'upload.

## Test ajouté
`manualCloudBackupUsesAndPersistsTheSameAcknowledgedRevisionAsWorker` vérifie le câblage du chemin manuel : lecture du dernier acquittement, transmission au dépôt, persistance de la nouvelle révision, contrôle du compte et classification des conflits.

Le test est ajouté mais n'a pas été exécuté, conformément à la consigne de différer la campagne globale.

## Point restant identifié — restauration ZIP sur un appareil déjà synchronisé
L'import ZIP remplace les profils locaux dans `PlayerProfileBackupArchive`, mais ne transporte pas la révision cloud (ce qui est souhaitable : une révision d'un autre appareil ne doit pas être considérée comme acquittée localement). En revanche, sur un appareil qui possède déjà un statut cloud pour le même identifiant de profil, l'import ne réinitialise pas actuellement l'ancienne révision locale. Une archive ancienne restaurée sur ce même appareil pourrait donc conserver un ancien jeton d'acquittement et être envoyée comme si elle représentait encore la version connue du cloud.

Aucune modification précipitée n'a été faite dans ce chemin : l'invalidation du statut doit être coordonnée avec les travaux WorkManager déjà en vol et avec le retour arrière de l'import. Ce point reste explicitement ouvert pour le groupe suivant ; aucun envoi Supabase ni changement de données distantes n'a été effectué pendant cet audit.

## Vérifications effectuées
- Relecture GitHub après écriture : code UI et test relus ; les assertions de câblage attendues sont présentes.
- Branche : `android/rebuild-from-main`.
- Comparaison avec `main` : branche en avance de 2583 commits, en retard de 0.
- SHA de `main` inchangé : `592b02bbe25cf575beaa6bb1983b6cbb95f3465a`.
- Aucun test, lint, build, compilation, APK ou workflow Actions lancé.
- Aucune opération Supabase effectuée.
