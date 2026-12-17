# Groupe 4673–4692 — audit du cycle de vie de suppression de compte

Date de l’audit : 2026-12-17
Branche : `android/rebuild-from-main`
Nature : audit en lecture seule ; aucun correctif applicatif ou SQL publié.

## Périmètre vérifié

- Écran Paramètres et carte de compte Android.
- Méthodes d’authentification et déconnexion dans `SupabaseAuthRepository`.
- Contraintes de clés étrangères de la base Supabase active vers `auth.users`.
- Fonctions SQL et triggers visibles dans les schémas applicatifs.
- Buckets, objets et politiques de `storage.objects`.
- Recherche du dépôt pour des points d’entrée de suppression de compte.

## 1. L’application ne propose pas de suppression de compte

La carte de compte Android expose l’actualisation de session et la déconnexion. La boîte de dialogue précise que la déconnexion ne supprime pas les données locales.

La méthode `SupabaseAuthRepository.signOut()` :
- tente de retirer le token FCM de l’installation ;
- appelle `/auth/v1/logout` pour révoquer la session ;
- efface durablement les éléments de session locaux.

Elle ne supprime pas l’utilisateur Supabase, ses profils distants, son appartenance à une alliance ni ses fichiers. Aucun appel de suppression de compte, route d’administration Auth ou fonction Edge de suppression n’a été trouvé dans les chemins examinés et dans les recherches du dépôt.

**Conclusion : déconnexion ≠ suppression de compte.** L’application Android ne fournit actuellement aucun parcours permettant à l’utilisateur de demander l’effacement de son compte.

## 2. Dépendances réelles vers auth.users

Inspection du catalogue PostgreSQL de la base active : plusieurs références utilisent CASCADE, mais quatre familles de données peuvent bloquer une suppression.

| Table / colonne | Règle | Conséquence |
|---|---|---|
| `public.alliances.created_by` | RESTRICT | Le compte créateur ne peut pas être supprimé tant que l’alliance le référence. Il faut transférer la propriété ou traiter explicitement l’alliance. |
| `public.alliance_messages.author_user_id` | RESTRICT | Un message encore présent bloque la suppression de son auteur. |
| `public.alliance_member_notifications.author_user_id` | RESTRICT | Une notification rédigée par le compte bloque sa suppression. |
| `public.app_improvement_replies.author_id` | RESTRICT | Une réponse publiée bloque la suppression de son auteur. |

Autres références observées :
- CASCADE : identités et sessions Auth, membres d’alliance, demandes d’adhésion, notifications destinataires, vérifications de profil, tokens push, profils joueurs, sauvegardes de profils cloud, invitations créées par le compte, demandes d’amélioration créées par le compte et soumissions d’événements.
- Sans clause de suppression explicite : notamment `reviewed_by` dans les demandes d’adhésion et les demandes d’amélioration. Ces références se comportent comme NO ACTION et peuvent aussi bloquer la suppression si elles pointent vers le compte.

La table `app_improvement_replies` référence aussi sa demande par CASCADE : supprimer la demande entraîne ses réponses, mais cela ne résout pas la FK RESTRICT de l’auteur lorsque la suppression part directement de `auth.users`.

## 3. État agrégé observé au moment de l’audit

Comptages effectués sans sélectionner ni afficher d’identifiants personnels :
- 1 alliance existante, avec créateur renseigné ;
- 0 message d’alliance ;
- 0 notification de membre ;
- 1 réponse à une proposition d’amélioration, liée à une demande utilisateur.

Ces totaux démontrent que certaines tables contenant des références bloquantes sont effectivement utilisées, mais ils ne permettent pas d’attribuer chaque ligne à un utilisateur donné. Aucun identifiant de compte ni contenu de message n’a été extrait.

## 4. Fichiers Supabase Storage

Deux buckets privés existent :
- `player-profile-backups` ;
- `app-improvement-attachments`.

Au moment de la vérification, les deux buckets contenaient zéro objet. Les politiques permettent aux utilisateurs de supprimer leurs propres sauvegardes de profils, mais les objets Storage n’ont pas de FK vers `auth.users` garantissant leur suppression en cascade. Le propriétaire et le chemin sont des métadonnées Storage, pas une relation référentielle suffisante pour assurer l’effacement du compte.

Les futures suppressions devront donc nettoyer explicitement les objets sous le préfixe utilisateur, dans les deux buckets, et vérifier le résultat. Il faut également traiter les versions/objets archivés si le versioning est activé.

## 5. Fonctions et triggers

Aucune fonction SQL applicative de suppression d’utilisateur ou d’effacement global n’a été trouvée dans les schémas examinés. Les triggers applicatifs visibles concernent le nettoyage des pièces jointes de propositions après suppression d’une demande, pas la suppression d’un utilisateur Auth.

La fonction de nettoyage d’attachements ne constitue donc pas un mécanisme général d’effacement de compte.

## 6. Risques et décision technique

Un simple appel de suppression Auth échouerait pour les comptes encore référencés par les FK RESTRICT/NO ACTION. À l’inverse, supprimer ou anonymiser ces lignes sans règles métier pourrait casser l’historique d’alliance, les messages, les notifications ou l’attribution des réponses.

Le futur parcours doit être conçu comme une opération serveur privilégiée, authentifiée et idempotente, et non comme une requête administrative depuis Android :

1. Vérifier la session et l’identité du demandeur côté serveur ; interdire toute suppression d’un autre compte.
2. Prévoir le transfert du rôle de créateur/propriétaire d’une alliance, ou une procédure explicite de dissolution si aucun transfert n’est possible.
3. Définir une règle d’anonymisation ou de conservation pour les messages, notifications et réponses ; ne pas effacer arbitrairement l’historique partagé.
4. Neutraliser les références `reviewed_by` et autres colonnes sans CASCADE, après vérification de leur nullabilité et des règles d’audit.
5. Supprimer les profils, demandes, appartenances, tokens et données privées conformément à la politique retenue.
6. Supprimer explicitement les objets Storage et leurs versions, avec reprise possible en cas d’échec.
7. N’effectuer la suppression Auth qu’après traitement des dépendances ; rendre l’opération reprenable et journaliser son état sans conserver de données superflues.
8. Ajouter des tests SQL et Android couvrant les comptes sans alliance, créateurs R5, auteurs de messages/réponses, comptes avec sauvegardes, et interruptions à chaque étape.

Le traitement des alliances et de l’historique partagé exige une décision produit : transfert, anonymisation ou suppression. Cette règle ne doit pas être inventée dans une migration technique.

## 7. Décision sur ce groupe

**Audit terminé, rapport uniquement.** Aucun changement Kotlin, SQL, RLS, Storage ou donnée de production n’a été effectué. Aucun compte n’a été supprimé ni modifié.

Le chantier de réconciliation de l’historique des migrations Supabase reste un prérequis avant toute migration DDL. Les constats de ce rapport doivent être intégrés à une conception cohérente du parcours d’effacement, plutôt que corrigés par des modifications isolées de clés étrangères.

Aucun test, lint, compilation, build, APK ou GitHub Actions n’a été lancé, conformément à la consigne de différer la campagne globale jusqu’à la fin des audits.
