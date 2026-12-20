# Lots 5033–5072 — audit restauration ZIP, interruptions et cohérence cloud

Date : 2026-12-17  
Branche : `android/rebuild-from-main`  
Nature : audit ciblé et rapport uniquement. Aucun correctif partiel n'était justifié par les vérifications de ce groupe.

## Périmètre vérifié

- `PlayerProfileBackupArchive.kt` : export, staging ZIP, validation du répertoire central, empreintes SHA-256, import SAF et import cloud, commit SharedPreferences, rollback et nettoyage.
- `BackupStorageCoordinator.kt` : verrou exclusif et invalidation des générations d'autosave.
- `CloudProfilePendingSnapshotStore.kt` : enveloppes atomiques, compteurs de génération, journal d'acquittement et reprise après interruption.
- `CloudProfileAutoSyncWorker.kt` : snapshot local, contrôle de compte, transfert et persistance de la révision distante.
- Tests existants de `PlayerProfileBackupArchiveTest`, `BackupStorageCoordinatorTest`, `CloudProfilePendingSnapshotStoreTest` et tests de restauration cloud.

## Résultats confirmés

1. **ZIP incomplet ou altéré** : le flux source est borné avant parsing. Le ZIP est ouvert aussi avec `ZipFile` pour exiger un répertoire central valide ; les entrées locales et centrales doivent correspondre. Les entrées inattendues, doublons, chemins dangereux, tailles excessives et empreintes incorrectes sont rejetés avant le remplacement des préférences.
2. **Interruption pendant le staging** : le fichier ZIP temporaire est supprimé dans `finally`. Les images temporaires déjà créées sont supprimées si le staging échoue ; les entrées staged sont ensuite nettoyées par le propriétaire du résultat.
3. **Interruption pendant la copie des images** : les images sont écrites dans des fichiers temporaires, synchronisées, vérifiées par SHA-256, puis renommées avant que les profils ne référencent leurs URI.
4. **Interruption avant le commit des profils** : les images nouvellement créées restent non référencées et le nettoyage de démarrage peut les supprimer. Les images déjà présentes ne sont pas supprimées par l'échec d'un import.
5. **Commit SharedPreferences refusé** : le code restaure les valeurs antérieures avec leurs types exacts, y compris les marqueurs de migration, les clés Coach/SvS, les routines et l'identifiant d'alliance restauré. Si le rollback échoue également, les nouvelles images sont conservées par sécurité au lieu de risquer des références cassées.
6. **Commit réussi puis arrêt du processus** : les fichiers d'image sont déjà synchronisés et renommés avant que les préférences ne publient les références. Le nettoyage au redémarrage conserve les images effectivement référencées.
7. **Autosaves en concurrence avec ZIP** : import SAF et import cloud invalident les générations avant et après l'opération sous le même verrou que l'allocation des générations. Cela empêche une ancienne sauvegarde locale mise en attente d'écraser l'état restauré.
8. **Snapshots cloud en attente** : l'outbox utilise des fichiers atomiques, un compteur monotone persistant et un journal d'acquittement. L'acquittement est enregistré avant suppression du payload ; une reprise après crash termine le nettoyage sans rejouer un snapshot déjà acquitté.
9. **Restauration cloud sans progression Coach** : les chemins individuels et groupés ont désormais un comportement cohérent : ils suppriment la progression locale orpheline et marquent la migration comme terminée lorsque l'ancienne ligne cloud n'a pas de progression.
10. **Historique Gorilla et préférences de progression** : les restaurations ZIP et cloud utilisent maintenant les données liées au profil et les marqueurs associés, sans réintroduire l'ancienne préférence Gorilla globale.

## Couverture de tests existante

L'audit a retrouvé des tests dédiés aux imports complets, aux archives rejetées, à la conservation des captures préexistantes, au nettoyage des images orphelines, aux préférences mal typées, au rollback des clés Coach/SvS et à la coordination des autosaves. Les tests de l'outbox couvrent les générations, les fichiers corrompus et les interruptions entre acquittement et suppression.

Aucun test n'a été exécuté pendant cette phase, conformément à la consigne de différer la campagne globale jusqu'à la fin des chantiers.

## Risques restant ouverts — hors correction locale sûre

- **Fencing cloud après restauration ZIP** : le worker peut avoir préparé un ancien snapshot avant la restauration, puis envoyer cet ancien état après la libération du verrou local. Un contrôle Kotlin supplémentaire ne ferme pas la fenêtre de course au moment de la requête distante. Le correctif complet exige une époque/fence vérifiée atomiquement côté Supabase, ainsi que la migration de tous les chemins d'écriture (worker et sauvegarde manuelle). Le déploiement reste bloqué par la divergence déjà documentée entre l'historique live Supabase et les fichiers de migration disponibles.
- **Réconciliation des anciennes archives** : les ZIP anciens qui ne contiennent pas le champ `localProgressPreferencesJson` ne remplacent pas les préférences locales Coach/SvS. Ce comportement de compatibilité évite d'effacer des données qui ne figurent pas dans l'archive, mais doit rester visible dans le parcours utilisateur de restauration.
- **Outbox non utilisée comme remplacement universel du worker** : le stockage durable de snapshots est robuste en lui-même, mais ne résout pas la course de fencing cloud décrite ci-dessus et ne doit pas être présenté comme la preuve qu'un snapshot envoyé est encore actuel.

## Conclusion

Aucun nouveau défaut local confirmé dans le périmètre ZIP/rollback/nettoyage de ce groupe. Les chemins de reprise locaux sont cohérents avec les invariants attendus ; le risque majeur restant est la validation atomique côté serveur des snapshots cloud après une restauration locale. Aucun changement de code, aucune migration SQL et aucune donnée Supabase de production n'ont été modifiés.

## Vérifications différées

- Pas de tests unitaires ou instrumentés exécutés.
- Pas de lint, compilation, build, APK ou GitHub Actions lancés.
- Pas de migration ou modification de RLS Supabase appliquée.
