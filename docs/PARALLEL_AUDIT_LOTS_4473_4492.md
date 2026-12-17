# Groupe 4473–4492 — audit préalable au fencing cloud

## Résultat

Groupe consacré à la préparation de l'implémentation du fencing PostgreSQL contre les envois cloud obsolètes déclenchés avant une restauration locale.

**Aucune migration SQL ni modification Android partielle n'a été publiée.** Une migration qui ajouterait seulement un epoch, sans déplacer simultanément tous les chemins d'écriture vers les RPC protégées, laisserait le chemin REST direct capable de contourner le mécanisme. Ce serait une protection illusoire.

## État vérifié sur la branche

- Table `public.game_account_profiles` : clé primaire `(user_id, profile_id)`, champs `profile_name`, `state`, `updated_at`.
- RLS activée, politiques SELECT/INSERT/UPDATE/DELETE limitées à `auth.uid() = user_id`.
- Le rôle `authenticated` dispose encore des privilèges directs SELECT, INSERT, UPDATE et DELETE.
- `SupabaseAuthRepository.syncGameAccountProfile` lit `updated_at`, compare la dernière révision connue par l'appareil, puis effectue directement un POST/PATCH REST.
- `CloudProfileAutoSyncWorker` prépare un instantané sous `BackupStorageCoordinator.withExclusive`, puis libère le verrou local avant l'appel réseau.
- La sauvegarde manuelle de `CloudPlayerProfileBackupCard` utilise le même chemin de synchronisation.
- La restauration individuelle et la restauration groupée des profils cloud écrivent les données locales sous verrou.
- La restauration ZIP recharge les profils locaux, mais ne peut pas révoquer un instantané déjà détenu par un worker en cours.

## Fenêtre de course toujours possible

1. Un worker capture le profil local et son état Coach.
2. Le verrou local est libéré.
3. L'utilisateur importe une sauvegarde ZIP ou restaure un profil cloud.
4. L'ancien worker reprend son appel réseau.
5. Le CAS sur `updated_at` peut réussir si la ligne cloud n'a pas changé entre la lecture et l'écriture, même si l'instantané est devenu obsolète localement.

Le CAS de révision protège contre une modification distante concurrente déjà connue. Il ne prouve pas que l'instantané est encore autorisé après une restauration locale.

## Architecture requise avant activation

Le prochain correctif doit être livré comme un ensemble cohérent :

1. Table de fencing dédiée, indexée par `(user_id, profile_id)`, afin de ne pas créer de fausses lignes de profil cloud lors d'une réservation.
2. RLS activée et politique de lecture strictement propriétaire sur cette table.
3. RPC de réservation de restauration : crée/ verrouille la ligne de fencing, vérifie `auth.uid()`, incrémente un epoch monotone et retourne le nouvel epoch.
4. RPC d'écriture cloud : verrouille la même ligne, vérifie propriétaire, epoch attendu et révision distante attendue, puis écrit le profil et retourne la nouvelle révision.
5. Appel Android RPC via la session utilisateur, sans clé service_role ni SECURITY DEFINER public permissive. Si SECURITY DEFINER est indispensable, fonction dans un schéma non exposé, `search_path` fixé, vérification explicite de `auth.uid()`, EXECUTE révoqué à PUBLIC/anon puis accordé au seul rôle nécessaire.
6. Stockage durable de l'epoch dans le statut local du profil, conservé dans les transitions QUEUED/SYNCING/ERROR/CONFLICT.
7. Le worker et la sauvegarde manuelle doivent capturer l'epoch avant de prendre leur instantané et le transmettre sans le relire après capture.
8. Les restaurations cloud individuelles et groupées doivent réserver un nouvel epoch avant de déclarer la restauration terminée.
9. L'import ZIP hors ligne doit rester explicitement non synchronisable tant qu'une réconciliation serveur n'a pas obtenu un nouvel epoch. Il ne doit jamais inventer ni réutiliser un jeton.
10. Après migration et vérification de tous les appelants, retirer INSERT/UPDATE directs sur `game_account_profiles` au rôle authenticated; conserver la lecture RLS et traiter séparément le besoin de suppression.

## Compatibilité et reprise

- Les installations anciennes sans epoch local ne doivent pas recevoir automatiquement un epoch arbitraire : elles doivent passer par une réconciliation contrôlée.
- Si une restauration réserve un epoch puis échoue localement, l'invalidation des anciens workers est conservatrice et sûre; l'interface doit permettre une nouvelle tentative.
- Si le serveur accepte un envoi mais que l'appareil tombe avant de persister la révision, le prochain envoi doit échouer en conflit et demander une réconciliation plutôt que rejouer aveuglément.
- Les suppressions cloud et les créations initiales doivent être sérialisées avec le même mécanisme afin de ne pas ouvrir de voie de contournement.

## Contrôles effectués

- Lecture de la migration initiale de `game_account_profiles`.
- Relecture des implémentations de synchronisation automatique, manuelle et du statut local.
- Relecture des chemins de restauration individuelle, groupée et ZIP.
- Vérification des pratiques Supabase actuelles pour les fonctions RPC, les privilèges EXECUTE et le `search_path`.
- Aucun appel SQL sur le projet Supabase réel; aucune donnée distante modifiée.

## Décision

Groupe d'audit et de spécification terminé. Le code de fencing n'est pas encore implémenté. Le prochain lot doit couvrir migration SQL + RPC + transport Android + toutes les restaurations + tests SQL/Kotlin dans une même livraison. Les tests, compilations et APK restent différés conformément à la consigne générale.
