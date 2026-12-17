# Groupe 4493–4512 — vérification Supabase réelle et prérequis de migration

## Résultat

Audit en lecture seule du projet Supabase relié au dépôt, pour éviter de concevoir une migration sur une représentation SQL qui ne correspondrait pas à la base réellement utilisée.

**Aucune migration appliquée. Aucune ligne ni donnée métier modifiée.**

## Projet Supabase vérifié

- Projet : `land-of-jail-assistant`
- Référence : `cegtwxvidiiqgyfqzdix`
- Région : `eu-west-1`
- État : `ACTIVE_HEALTHY`
- PostgreSQL : `17.12.0.000`

## État réel de `game_account_profiles`

La table existe en production et RLS est activée.

- Clé primaire : `(user_id, profile_id)`
- Colonnes : `user_id uuid`, `profile_id text`, `profile_name text`, `state jsonb`, `updated_at timestamptz`.
- RLS activée, `FORCE ROW LEVEL SECURITY` non activé.
- Politiques présentes : SELECT, INSERT, UPDATE et DELETE, chacune filtrée sur `auth.uid() = user_id`.
- Privilèges SQL accordés à `authenticated` : SELECT, INSERT, UPDATE et DELETE.
- Le schéma `private` existe et accorde USAGE à `authenticated`.

Conséquence : la RLS empêche l'accès aux lignes d'autres propriétaires, mais elle ne bloque pas les écritures directes du propriétaire. Le futur RPC de fencing devra donc devenir l'unique chemin d'écriture après migration des clients.

## Découverte importante : dérive entre migrations du dépôt et historique réel

L'historique Supabase réel contient notamment les versions `20261123125231` (`restrict_game_account_profiles_to_authenticated_users`), ainsi que des versions de migrations dont les noms et versions diffèrent des fichiers actuellement présents dans `supabase/migrations`.

Le dépôt contient actuellement la migration initiale `20261123124619_add_private_game_account_profiles.sql`, mais pas de fichier correspondant à cette version de restriction dans le répertoire migrations de la branche.

Cette divergence doit être réconciliée avant tout déploiement SQL : appliquer une nouvelle migration à l'aveugle risquerait de masquer une migration historique absente du dépôt ou de créer un état différent entre les environnements.

## Conséquences pour le fencing

Le schéma dédié `private` est déjà présent. Le mécanisme pourra donc suivre la convention du dépôt : implémentation privilégiée dans `private`, enveloppe RPC `SECURITY INVOKER` dans `public`, révocation de EXECUTE sur la fonction privée, et vérification explicite de `auth.uid()` dans la fonction qui réalise les opérations privilégiées.

La documentation Supabase actuelle confirme :
- préférer `SECURITY INVOKER` lorsque possible ;
- pour une fonction `SECURITY DEFINER`, fixer `search_path = ''`, qualifier tous les objets et vérifier le propriétaire dans le corps ;
- révoquer explicitement EXECUTE à `PUBLIC` et `anon`, puis accorder uniquement au rôle requis.

Sources :
- https://supabase.com/docs/guides/database/functions
- https://supabase.com/docs/guides/database/postgres/row-level-security

## Contrôles effectués

- Lecture des migrations présentes dans la branche.
- Lecture de l'historique de migrations du projet Supabase connecté.
- Lecture des métadonnées de la table et de ses colonnes.
- Lecture des politiques RLS, privilèges SQL et ACL du schéma `private`.
- Aucun SELECT de contenu de profil ni de donnée personnelle métier.
- Aucune migration, DDL, DML, écriture ou suppression exécutée.

## Décision

Le socle réel est maintenant confirmé. Le prochain lot doit réconcilier l'historique des migrations dans le dépôt et préparer les fonctions SQL de fencing sans les appliquer avant l'intégration Android complète. Le point de contrôle bloquant est la migration historique manquante/décalée, pas la disponibilité du projet Supabase.
