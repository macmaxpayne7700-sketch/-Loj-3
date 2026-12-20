# Audit parallèle — lots 4633–4652
Date : 2026-12-17
Branche : `android/rebuild-from-main`
Périmètre : confidentialité du roster, visibilité des profils joueurs, fonctions RPC de vérification, permissions SQL et appels Android.

## Résultat
Audit en lecture seule. Aucun code Kotlin/SQL, aucune migration et aucune donnée Supabase n'ont été modifiés. Un écart concret entre l'autorisation de l'interface et celle du serveur a été confirmé pour la consultation des vérifications de profils.

## 1. RLS du roster et des profils
État constaté sur Supabase :
- `alliance_members` : RLS activée. La lecture autorise l'utilisateur à voir sa propre ligne ou les lignes de son alliance via `private.is_alliance_member`.
- `alliances` : RLS activée. La lecture est limitée aux membres de l'alliance ou à son créateur.
- `player_profiles` : RLS activée. La politique de lecture délègue à `private.can_view_player_profile(user_id)`.
- `game_account_profiles` : la politique existante reste limitée au propriétaire (constat des audits précédents).
- `alliance_profile_verifications` : RLS activée, accès direct refusé par une politique `USING(false)` / `WITH CHECK(false)`; les privilèges SQL directs sont révoqués pour anon et authenticated.

La fonction `private.can_view_player_profile` utilise une jointure entre l'appartenance du lecteur et celle de la cible dans une même alliance :
- R5 : peut voir les profils des membres de son alliance ;
- R4 : peut voir les profils R4/R3/R2/R1 de son alliance ; l'exception développeur est évaluée côté serveur ;
- autres rangs : seulement leur propre profil.
Le roster Android lit les adhésions, puis demande uniquement les colonnes `user_id, player_name, power_text, hero_data, robot_data, updated_at` de `player_profiles`. La politique RLS s'applique donc également à cette lecture directe. La colonne `troop_data` existe dans la table mais n'est pas demandée par cette requête Android.

## 2. Écart d'autorisation confirmé : vérifications de profils
La fonction privée `private.fetch_alliance_profile_verifications(uuid)` :
- vérifie que l'appelant est authentifié ;
- vérifie seulement que l'appelant est membre de l'alliance demandée ;
- retourne pour tous les membres de l'alliance les compteurs, états vérifiés et confirmations ;
- inclut notamment les identifiants des vérificateurs, leurs noms de joueur et les dates de confirmation.

La fonction publique `fetch_alliance_profile_verifications(uuid)` est SECURITY INVOKER, avec `search_path = ''`, et son exécution est accordée à `authenticated`. Elle appelle la fonction privée SECURITY DEFINER, dont l'exécution est également accordée à authenticated. L'exécution anon est refusée.

Côté Android, `AllianceScreenRestored.kt` ne charge ces informations que si `permissions.canManageAlliance` est vrai (R4/R5 confirmé par le serveur). Mais la fonction RPC ne vérifie pas ce rang : tout membre authentifié de l'alliance peut appeler directement le RPC et récupérer les identités des vérificateurs. Masquer le bouton ou l'appel dans l'interface ne constitue pas une protection serveur.

**Risque :** divulgation intra-alliance de la liste des vérificateurs et de leurs dates de confirmation à des membres R1–R3. Ce n'est pas une fuite inter-alliance démontrée : la fonction vérifie bien l'appartenance à l'alliance demandée.

**Correction recommandée :** renforcer la fonction privée avec un contrôle serveur explicite du rang R4/R5 (et préserver la règle développeur déjà prévue dans les permissions de l'interface, si elle doit s'appliquer). Vérifier l'appartenance de l'appelant à cette même alliance dans la même condition. Ajouter des tests SQL/RPC pour R1, R3, R4, R5, non-membre, utilisateur non authentifié et appelant développeur. La règle UI doit rester une amélioration d'expérience, jamais le contrôle d'accès principal.

## 3. Fonctions auxiliaires et droits d'exécution
- Les helpers privés `is_alliance_member`, `is_alliance_owner`, `can_manage_alliance` et `can_view_player_profile` sont SECURITY DEFINER avec `search_path = ''` et objets qualifiés ; anon ne peut pas les exécuter directement.
- Les anciennes fonctions homonymes dans `public` sont SECURITY DEFINER avec `search_path = public`, mais les ACL observées ne permettent pas leur exécution par anon ni authenticated. Elles ne constituent donc pas un chemin d'appel direct pour ces rôles.
- Les wrappers publics de vérification sont SECURITY INVOKER, `search_path = ''`, et réservés à authenticated.

## 4. Privilèges de tables
Les métadonnées SQL exposent encore des privilèges larges (y compris certains privilèges de modification et privilèges de structure) pour anon/authenticated sur `alliance_members`, `alliances` et `player_profiles`. Les politiques RLS observées n'accordent pas à anon de lignes et limitent les opérations authenticated. Aucun contournement RLS direct n'a été démontré dans cet audit. Il reste néanmoins recommandé de réduire les grants au strict nécessaire, dans une migration coordonnée avec les RPC d'administration déjà audités, plutôt que de révoquer isolément des droits qui pourraient casser les flux actuels.

## 5. Conclusion et suite
- Roster et profils : cloisonnement inter-alliance observé dans les politiques RLS.
- Sauvegardes de profils de jeu : lecture propriétaire uniquement.
- Vérifications de profils : défaut d'autorisation serveur confirmé, limité à la confidentialité intra-alliance.
- Aucun accès anon direct confirmé aux fonctions privées/publiques de vérification.
- Les incohérences d'historique des migrations Supabase relevées dans les groupes 4493–4552 restent un préalable bloquant à toute migration de correction. Ne pas déployer cette correction avant réconciliation de l'historique et vérification de sa provenance.
- Aucun test, lint, compilation, build, APK ou GitHub Actions exécuté, conformément à la consigne de différer la campagne globale jusqu'à la fin des lots.
