# Groupe 4693–4712 — audit confidentialité et conservation des données

Date : 2026-12-17
Branche : `android/rebuild-from-main`
Nature : audit en lecture seule ; aucun correctif ni changement de données.

## Périmètre

- Profils joueurs et visibilité par rang d’alliance.
- Demandes d’amélioration, réponses, noms d’auteurs et pièces jointes.
- Vérifications de profils d’alliance.
- Notifications et messages d’alliance.
- Stockage local temporaire des photos de propositions.
- RLS, privilèges SQL, fonctions SECURITY DEFINER et buckets Storage de la base Supabase active.

## 1. Profils joueurs : séparation RLS et minimisation des données

La table `player_profiles` a RLS activé et sa politique de lecture s’appuie sur `private.can_view_player_profile`. La fonction vérifie que le lecteur et la cible sont dans la même alliance :
- R5 : accès aux profils de tous les rangs de son alliance ;
- R4 : accès aux profils R4/R3/R2/R1 ;
- autres rangs : uniquement leur propre profil.

L’application ne télécharge pas toutes les colonnes : elle sélectionne `user_id, player_name, power_text, hero_data, robot_data, updated_at`. Elle ne sélectionne pas `troop_data`. Le profil joueur contient donc des données de jeu structurées visibles selon la règle de rang, et non une exposition générale à tous les membres.

**Point de durcissement :** le catalogue PostgreSQL accorde encore à `anon` et `authenticated` des privilèges SQL très larges sur `player_profiles` (dont DELETE, INSERT, UPDATE et TRUNCATE). Les politiques RLS visibles sont limitées à `authenticated` et ne donnent aucune règle à `anon`, ce qui réduit l’accès effectif, mais ces privilèges anonymes sont inutiles et augmentent la surface de risque si une politique change ultérieurement. Revoir les grants explicites et ne conserver que les opérations nécessaires.

## 2. Vérifications de profils : défaut d’autorisation confirmé

La fonction active `private.fetch_alliance_profile_verifications(uuid)` :
- vérifie que l’appelant est authentifié ;
- vérifie qu’il est membre de l’alliance demandée ;
- retourne les compteurs, les identifiants des vérificateurs, leurs noms de jeu et les dates de vérification.

Elle ne vérifie pas le rang R4/R5. Or l’interface ne présente normalement ces informations qu’aux gestionnaires, mais le wrapper RPC est exécutable par tout utilisateur authentifié. Un membre R1, R2 ou R3 peut donc appeler directement la fonction et obtenir les détails des vérifications de son alliance.

C’est une autorisation serveur manquante, déjà repérée dans l’audit 4633–4652 et re-confirmée sur la base active. Il faut ajouter le contrôle de rang côté fonction privée, et prévoir des tests R1/R2/R3 refusés, R4/R5 autorisés (avec traitement explicite de l’éventuelle exception développeur). Le contrôle UI seul ne protège pas le RPC.

## 3. Propositions d’amélioration : cloisonnement correct

Les politiques actives limitent :
- la lecture des propositions à leur auteur ou au développeur ;
- la lecture des réponses à l’auteur de la proposition ou au développeur ;
- l’obtention des noms d’auteurs à la fonction dédiée qui exige `private.is_app_developer()`.

La fonction `fetch_app_improvement_author_names` est SECURITY DEFINER avec `search_path = ''`, limite la demande à 100 identifiants et vérifie le rôle développeur. Son wrapper public est exécutable par authenticated, mais le contrôle privé est appliqué à chaque appel.

Les propositions sont créées et traitées via des RPC dédiés ; la suppression est réservée au développeur. Aucun accès transversal aux descriptions ou réponses d’autres utilisateurs n’a été mis en évidence dans les politiques examinées.

## 4. Pièces jointes : bucket privé et contrôle par propriétaire

Le bucket `app-improvement-attachments` est privé, limité à 5 Mo et aux formats JPEG/PNG/WebP. L’upload exige un chemin contenant l’identifiant du compte et celui de la proposition, et la politique vérifie que la proposition appartient à l’appelant. La lecture exige que l’appelant soit l’auteur de la proposition ou un développeur. La suppression des objets est réservée au développeur ; le trigger de suppression d’une proposition nettoie les objets associés à son identifiant.

Le bucket `player-profile-backups` est également privé, limité aux archives ZIP de 160 Mio, avec lecture, upload et suppression sous le préfixe de l’utilisateur connecté.

Ces protections sont cohérentes avec les règles de confidentialité attendues. Les objets Storage ne bénéficient toutefois pas d’une cascade FK vers Auth : un futur effacement de compte devra explicitement supprimer les objets des deux buckets.

## 5. Données temporaires de photo : conservation locale après déconnexion

L’écran des propositions conserve une photo en attente dans un fichier privé de l’application `pending_idea_photo_<requestId>.bin` et garde son identifiant/MIME dans les préférences afin de permettre une reprise après échec réseau.

La méthode `SupabaseAuthRepository.signOut()` efface les clés de session, mais ne supprime pas ces clés de reprise ni le fichier temporaire de photo. Le contenu peut donc rester sur l’appareil après déconnexion et être rechargé lors d’une session ultérieure sur le même appareil. Le serveur vérifie encore le propriétaire de la proposition lors de l’upload/association, ce qui empêche normalement un autre compte d’attacher cette photo à la proposition d’origine ; cela ne règle toutefois pas la conservation locale inattendue.

Correctif à prévoir : lier l’état de reprise à l’identifiant du compte propriétaire, ne jamais le présenter/rejouer sous un autre compte, et prévoir une suppression explicite/automatique du fichier et des préférences lors d’une déconnexion ou d’un changement de compte, avec une règle claire pour les transferts réellement en cours.

## 6. État agrégé observé

Comptages agrégés uniquement, sans extraire d’identifiants ni de contenus :
- 1 profil joueur ;
- 1 proposition d’amélioration et 1 réponse ;
- 0 vérification de profil ;
- 0 demande d’adhésion en attente ;
- 0 message d’alliance.

Les résultats ne permettent pas d’inférer des informations sur un utilisateur particulier. Les constats de sécurité proviennent des politiques, privilèges, définitions de fonctions et chemins applicatifs, pas du contenu de ces lignes.

## 7. Décision

**Groupe terminé, rapport uniquement.** Deux sujets concrets restent à corriger :
1. contrôle de rang R4/R5 dans le RPC de lecture des vérifications de profils ;
2. isolation et nettoyage du fichier de photo en attente lors des changements de compte.

Un durcissement supplémentaire des grants SQL de `player_profiles` est recommandé, sans retirer les accès nécessaires à l’application avant vérification des chemins d’écriture.

Aucun Kotlin, SQL, RLS, Storage ou donnée de production n’a été modifié. Aucun test, lint, compilation, build, APK ou GitHub Actions n’a été lancé, conformément à la consigne d’attendre la fin de tous les audits avant la campagne globale.
