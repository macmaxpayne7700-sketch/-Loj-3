# Audit parallèle — lots 4333–4352

## Périmètre
Concurrence entre appareils sur les profils de jeu et le Coach IA, contrôle des révisions cloud, reprise après interruption et statut de synchronisation.

## Défaut concret identifié
Le dépôt utilisait bien un compare-and-swap HTTP sur `updated_at`, mais la méthode de synchronisation relisait la révision cloud courante immédiatement avant chaque écriture et l'utilisait comme base sans vérifier qu'elle correspondait à la dernière version réellement acquittée par cet appareil.

Le CAS protégeait donc la fenêtre entre lecture et écriture, mais pas la divergence entre deux appareils. Exemple : l'appareil A avait synchronisé une version; l'appareil B envoyait une modification plus récente; lors d'une synchronisation ultérieure de A, A pouvait relire la nouvelle révision de B puis la remplacer avec son ancien état local. Même le rejeu après un arrêt survenu après le commit distant pouvait adopter cette révision non vue et écraser une modification concurrente.

## Correctif appliqué
- Le statut cloud local conserve désormais `remoteRevision`, la valeur exacte de `updated_at` renvoyée par la dernière écriture distante acquittée.
- Les transitions QUEUED, SYNCING, erreurs et reprises conservent cette révision; seules les synchronisations réussies la remplacent.
- Le worker transmet cette révision attendue au dépôt.
- `syncGameAccountProfile` compare la révision distante actuelle avec la dernière révision acquittée localement avant toute écriture.
- Une création n'est autorisée que si aucune révision n'est connue localement et qu'aucune ligne cloud n'existe. Une ligne déjà présente sans baseline connue est traitée comme conflit, pas comme autorisation d'écrasement.
- Après un CAS réussi, le dépôt retourne la nouvelle révision; le worker la persiste avec le statut SYNCED.
- Les divergences sont classées comme conflits terminaux, pas comme erreurs réseau à retenter automatiquement.

## Tests ajoutés
- Persistance de la révision distante au travers des transitions QUEUED et SYNCING, puis remplacement après succès.
- Refus d'un champ `remoteRevision` mal typé.
- Acceptation d'une première création sans révision, acceptation d'une révision identique, refus des divergences (ligne apparue, ligne disparue ou révision modifiée).
- Vérification du câblage worker → dépôt → révision acquittée.
- Tests écrits, non exécutés conformément à la consigne de différer la campagne globale.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileBatchIdentity.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStoreTest.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerPolicyTest.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`

## Compatibilité et limites
Les anciens statuts `SYNCED` ne contiennent pas de révision acquittée. Pour éviter d'écraser silencieusement une version cloud existante, une synchronisation automatique d'un profil cloud préexistant sans baseline locale sera désormais marquée en conflit. Il faudra recharger/réconcilier la version cloud avant de reprendre l'envoi. De même, si le processus s'arrête après le commit distant mais avant l'enregistrement local de la nouvelle révision, la reprise échoue en conflit plutôt que de risquer un écrasement; elle ne tente pas de deviner si l'écriture précédente avait abouti.

La révision est conservée dans les préférences locales du statut de synchronisation, pas dans les données exportées du ZIP. Une installation réinitialisée ou un autre appareil sans baseline se met donc en conflit de façon prudente.

## Vérifications et limites
- Sources modifiées, tests et rapport relus depuis `android/rebuild-from-main`.
- Aucun test, lint, compilation, build, APK ou workflow GitHub Actions exécuté.
- Aucune opération Supabase ni mutation de données cloud effectuée pendant cet audit.
