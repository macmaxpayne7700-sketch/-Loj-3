# Audit lots 4573–4592 — unicité d'appartenance aux alliances

Date : 2026-12-17  
Branche : `android/rebuild-from-main`  
Projet Supabase : `cegtwxvidiiqgyfqzdix`

## Objectif

Vérifier en profondeur la règle produit « un compte ne peut appartenir qu'à une seule alliance », déjà identifiée dans `docs/ALLIANCE_SERVER_REMEDIATION_PLAN.md`. Contrôle du schéma live, des fonctions transactionnelles et des appels Android. Toutes les requêtes Supabase de ce lot sont en lecture seule.

## 1. État du schéma live

La table `public.alliance_members` possède actuellement :
- une clé primaire sur `id` ;
- une contrainte unique sur `(alliance_id, user_id)` ;
- un index non unique sur `user_id` ;
- aucune contrainte unique globale sur `user_id`.

Cela empêche le doublon d'un même compte dans la même alliance, mais n'empêche pas le compte d'être membre de plusieurs alliances différentes.

Le contrôle agrégé live n'a trouvé actuellement aucun compte dans plusieurs alliances : `users_with_multiple_alliances = 0`. L'état des données est donc propre au moment de l'audit, mais le schéma ne garantit pas que cela reste vrai.

## 2. Chemins d'écriture vulnérables

Les définitions des fonctions PostgreSQL live ont été relues.

### Acceptation d'invitation — défaut confirmé

`private.accept_alliance_invite` :
- verrouille l'invitation avec `FOR UPDATE` ;
- insère le membre dans l'alliance cible ;
- ne vérifie pas si `auth.uid()` est déjà membre d'une autre alliance ;
- incrémente `uses` même si l'insertion est ignorée par le conflit sur `(alliance_id,user_id)`.

Conséquences :
- un compte déjà membre d'une autre alliance peut rejoindre une seconde alliance via invitation ;
- réutiliser une invitation pour la même alliance ne crée pas de doublon, mais consomme tout de même une utilisation supplémentaire.

### Demande d'adhésion

`private.submit_alliance_join_request` vérifie uniquement l'appartenance à l'alliance ciblée. Un compte membre d'une autre alliance peut donc déposer une demande.

### Approbation par un officier

`private.review_alliance_join_request` insère directement le membre dans l'alliance de la demande et ne vérifie pas l'appartenance du demandeur à une autre alliance. Le verrou de ligne sur la demande ne sérialise pas les demandes d'un même compte dans des alliances différentes.

### Création d'alliance

`private.create_alliance_as_r5` vérifie l'absence d'appartenance avant insertion. Cette vérification seule ne protège pas de deux créations concurrentes par le même compte, surtout si les demandes concernent des tags/serveurs différents. Une contrainte unique globale reste nécessaire.

## 3. App Android

`SupabaseAuthRepository.kt` appelle les RPC serveur pour :
- `accept_alliance_invite` ;
- `submit_alliance_join_request` ;
- `review_alliance_join_request` ;
- `create_alliance_as_r5`.

Le client ne constitue donc pas une barrière de sécurité : les vérifications doivent être garanties côté PostgreSQL. L'écran Android ne remplace pas la validation transactionnelle serveur.

Fichier relu : `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`, blob `fc7dca218d0901b17b5aee6531496e4c6113eff2`.

## 4. RLS et privilèges

La table est exposée avec des privilèges SQL larges pour `anon` et `authenticated`, mais RLS ne présente que les politiques SELECT et INSERT « creator joins as R5 » examinées. Aucune politique UPDATE/DELETE n'a été trouvée dans la liste retournée. Les privilèges SQL ne doivent donc pas être confondus avec un accès effectif : RLS continue de filtrer les opérations. Le rôle `anon` ne dispose pas de politique d'accès visible sur cette table.

Une revue distincte devra décider si les privilèges de table peuvent être réduits et si l'insertion directe du créateur R5 doit être remplacée par une RPC dédiée. Ce point ne doit pas être modifié dans le cadre d'un correctif partiel.

## 5. Correction recommandée — non appliquée

La correction complète devra être atomique et coordonnée :
1. conserver la contrainte actuelle `(alliance_id,user_id)` ;
2. ajouter une contrainte/index unique sur `user_id`, après vérification finale des doublons (aucun actuellement) ;
3. sérialiser les mutations d'appartenance par compte avec un verrou transactionnel commun, utilisé par création, invitation, demande et approbation ;
4. dans `accept_alliance_invite`, rendre l'acceptation de la même alliance idempotente sans incrémenter `uses`, et refuser une autre alliance ;
5. refuser la demande si le compte appartient déjà à une alliance ;
6. lors de l'approbation, verrouiller l'identité du demandeur et refuser si une autre appartenance existe ;
7. traiter les conflits d'unicité avec des erreurs métier compréhensibles ;
8. ajouter des tests SQL de concurrence et des tests Android des erreurs retournées.

Le verrou commun et l'index unique sont complémentaires : le verrou fournit un comportement métier contrôlé, l'index reste le dernier rempart contre toute voie d'écriture oubliée.

## 6. Décision de déploiement

Aucun changement n'a été appliqué à la base live ni au code Android. La réconciliation des 38 versions de migrations Supabase reste inachevée (sources historiques manquantes et divergences de versions). Il serait dangereux d'ajouter et d'appliquer une migration ordinaire avant d'avoir défini une stratégie de baseline/reconciliation qui préserve l'historique déjà appliqué.

Le correctif doit être livré dans un lot coordonné après résolution du registre des migrations ; ne pas appliquer `supabase db push` ni une migration isolée à ce stade.

## Vérifications et limites

- Contraintes, index, définitions de fonctions, politiques et privilèges consultés en lecture seule.
- Agrégat des appartenances multiples : zéro au moment de l'audit.
- Aucun identifiant personnel ni aucune ligne de membre n'a été extrait dans le rapport.
- Aucun SQL, aucune donnée et aucune politique modifiés.
- Aucun test, lint, compilation, build, APK ou GitHub Actions lancé, conformément à la consigne d'attendre la fin des lots.

## Résultat

Lot 4573–4592 : défaut serveur confirmé sur les invitations et les demandes/approbations d'alliance ; état des données actuellement sans doublon. Rapport uniquement, correction coordonnée à planifier après réconciliation des migrations.
