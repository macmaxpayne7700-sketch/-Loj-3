# Lot 427 — exactitude du compteur d'envoi cloud interrompu

## Défaut constaté

La sauvegarde cloud lit volontairement le dernier instantané durable `player_profiles_v1` sous `BackupStorageCoordinator.withExclusive`. C'est plus fiable que le paramètre Compose `localProfiles`, qui peut être en retard sur une sauvegarde locale mise en file.

En revanche, le message d'envoi partiel affichait le total `localProfiles.size`. Le nombre de profils déjà envoyés était exact, mais le dénominateur pouvait provenir d'un instantané différent : le message pouvait donc annoncer un total erroné.

## Correction

- Le total annoncé est maintenant fixé à partir de `cloudPayloads.size`, c'est-à-dire la liste validée et réellement utilisée pour l'envoi.
- Les sept traductions du message d'interruption utilisent ce même total.
- Le comportement d'envoi, l'ordre des écritures cloud, les identifiants de profil et les données locales ne changent pas.

## Vérification

- Relecture du bloc modifié : le total est affecté après constitution complète de l'instantané durable et avant la première écriture distante.
- Aucune référence à `localProfiles.size` ne subsiste dans le message partiel.
- Pas de test Compose ciblé disponible ou exécuté dans ce lot.
- Aucun build, lint, test global, workflow Actions ou APK lancé.
- Aucune donnée locale, session, archive cloud ou donnée Supabase modifiée.

Commit code : `778e0c1ac2cfa8968cb4caee29f1026e333b3c82`.

**Statut : correction UI intégrée, validation d'exécution restante.**
