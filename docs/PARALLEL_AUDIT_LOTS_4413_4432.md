# Groupe 4413–4432 — conception du fencing cloud pour les restaurations

## Sources vérifiées
- `supabase/migrations/20261123124619_add_private_game_account_profiles.sql`
- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileBatchIdentity.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt`
- Tests de l'identité de lot cloud et du worker.

## Constat
La table `public.game_account_profiles` a une clé primaire `(user_id, profile_id)`, un champ `state` et un `updated_at` généré côté serveur. Les politiques RLS autorisent le propriétaire authentifié à lire, insérer et mettre à jour sa ligne. Il n'existe pas dans cette migration de compteur de fencing ni de RPC transactionnelle qui impose un jeton de génération à chaque écriture.

Le client Android compare désormais `updated_at` à la dernière révision acquittée. Cette CAS détecte une version distante inattendue, mais elle ne sait pas qu'une restauration locale est en cours ou vient de remplacer le snapshot préparé par un worker.

## Architecture de protection retenue pour le chantier suivant
Un verrou client ne peut pas protéger une requête réseau déjà partie. Le fencing doit être vérifié dans la transaction qui modifie la ligne distante.

Proposition :
1. Ajouter un compteur entier monotone `restore_epoch` à la ligne du profil cloud, avec valeur initiale zéro et contrainte empêchant sa diminution.
2. Exposer une RPC authentifiée de préparation de restauration. Elle verrouille la ligne du profil (`SELECT ... FOR UPDATE`), vérifie `auth.uid()`, incrémente l'epoch et retourne la nouvelle valeur. La création initiale d'une ligne doit également être traitée sans contourner l'identité du propriétaire.
3. Exposer une RPC unique d'écriture du profil qui verrouille la même ligne, vérifie le propriétaire, compare l'epoch fourni à l'epoch courant et compare la révision distante attendue. Elle n'écrit que si les deux correspondent, puis retourne la nouvelle révision.
4. Faire utiliser cette RPC par tous les chemins d'écriture cloud concernés. Retirer les écritures REST directes qui pourraient contourner le fencing.
5. Le worker capture l'epoch au moment de préparer son snapshot. Après restauration, les écritures avec l'ancien epoch sont rejetées côté serveur.
6. La restauration locale ne doit déclarer son opération terminée qu'après obtention du nouveau fencing token ; en cas d'échec réseau, elle doit rester locale et ne pas annoncer une synchronisation sûre.
7. Ajouter des tests SQL/RPC pour les transactions concurrentes et des tests Android pour les réponses de conflit, la reprise et la conservation du jeton.

## Propriétés de concurrence
Les deux RPC et l'écriture doivent verrouiller la même ligne dans la même base. Si l'ancienne écriture obtient le verrou en premier, elle termine avant que la préparation de restauration n'incrémente l'epoch ; la restauration prend ensuite la nouvelle génération. Si la restauration incrémente l'epoch en premier, l'ancienne écriture est rejetée. Une vérification purement Android avant un appel REST séparé ne fournit pas cette garantie.

## Décision de ce groupe
Aucune migration ni modification du client n'a été publiée : le fencing ne serait pas effectif tant que tous les chemins d'écriture cloud n'utilisent pas la même primitive transactionnelle. Ajouter seulement la colonne ou seulement une vérification client créerait une impression de sécurité sans empêcher les anciens chemins REST de contourner le verrou.

## Vérifications
- Schéma SQL, RLS et méthodes Android relus.
- Aucun appel RPC exécuté et aucune donnée Supabase modifiée.
- Aucun test, lint, compilation, build, APK ou workflow Actions lancé.
- Suite recommandée : implémenter la migration transactionnelle, ses RPC, remplacer tous les chemins d'écriture, puis ajouter les tests de concurrence avant la campagne globale finale.