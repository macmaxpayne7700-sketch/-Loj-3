# Lots 439–440 — protections Alliance et stockage cloud

Branche auditée : `android/rebuild-from-main`.
Projet Supabase contrôlé : `land-of-jail-assistant` (`cegtwxvidiiqgyfqzdix`), état `ACTIVE_HEALTHY`.
Nature : audit SQL/catalogue en lecture seule et comparaison des migrations.
Aucune migration appliquée, aucune écriture SQL, aucun objet Storage, membre, demande, invitation, compte, profil, secret ou jeton modifié/supprimé.
Aucun test Android, build, workflow Actions ou APK lancé.

## Lot 439 — adhésions et invitations Alliance

### Constat serveur confirmé
Les fonctions live `private.accept_alliance_invite`, `private.submit_alliance_join_request` et `private.review_alliance_join_request` ne garantissent pas une adhésion unique globale par utilisateur.

- `accept_alliance_invite` insère avec `ON CONFLICT (alliance_id,user_id) DO NOTHING`, puis incrémente quand même `alliance_invites.uses`. Une adhésion déjà présente peut donc consommer une utilisation d'invitation.
- `submit_alliance_join_request` vérifie l'adhésion uniquement dans l'alliance cible ; l'index unique partiel existant ne limite les demandes en attente qu'au couple `(alliance_id,user_id)`.
- `review_alliance_join_request` verrouille bien la demande ciblée et refuse une demande déjà examinée, mais ne revalide pas une adhésion globale avant d'insérer le membre.
- La contrainte actuelle sur `alliance_members` est `UNIQUE(alliance_id,user_id)`, pas une unicité sur `user_id` seul.
- Les RPC de départ et d'exclusion cloud sont absentes du catalogue live.
- Le transfert R5 existant verrouille la ligne de l'alliance et valide le membre R4 cible ; il reste à tester avec des transactions concurrentes et les scénarios du dernier R5.

### Données observées
- Aucun utilisateur actuellement membre de plusieurs alliances.
- Aucune demande en attente en double pour un même utilisateur.
- Une demande approuvée, aucune en attente et aucune rejetée dans le jeu de données actuel.
Ces résultats sont un instantané, pas une garantie contre les courses futures.

### Décision
Corriger dans une migration coordonnée :
1. sérialiser les mutations d'adhésion par utilisateur, y compris les validations et acceptations d'invitation ;
2. vérifier l'adhésion globale avant insertion ;
3. n'incrémenter l'invitation que si une nouvelle adhésion a réellement été créée ;
4. définir et tester les règles de départ/exclusion, y compris le dernier R5 ;
5. préserver les verrous de ligne existants et ajouter des tests de concurrence/idempotence.
Ne pas ajouter une contrainte unique globale avant d'avoir défini les cas de migration des données existantes et la politique métier.

Statut : défauts confirmés ; conception de migration et tests non terminés ; aucune correction live appliquée.

## Lot 440 — stockage des archives cloud

### État live vérifié
- Bucket `player-profile-backups` présent et privé.
- Limite : 160 MiB ; type autorisé : `application/zip`.
- Politiques Storage observées : lecture, insertion et suppression, toutes limitées au premier dossier égal à `auth.uid()`.
- Aucune politique UPDATE : cohérent avec le client qui envoie `x-upsert: false` et crée un chemin d'objet unique ; la documentation Supabase indique qu'un upload simple exige INSERT et que l'upsert requiert en plus SELECT et UPDATE.
- Aucun objet présent dans ce bucket au moment du contrôle (0 objet, 0 octet).

### Décision
Les règles d'accès du bucket sont cohérentes avec le flux actuel d'upload sans remplacement. L'absence d'objet signifie toutefois qu'aucun essai réel de téléchargement, reprise TUS, suppression ou restauration ne peut être considéré comme validé. À faire avec un compte de test et un fichier de test, sans toucher aux sauvegardes d'un joueur.

Statut : configuration et politiques confirmées par lecture ; parcours réel non validé.

## Contrôle transversal — dérive des migrations

Comparaison de l'inventaire Git de `supabase/migrations` sur la branche cible (30 fichiers) avec l'historique live Supabase (38 versions).

- 18 fichiers locaux n'ont pas de version exacte correspondante dans l'historique live.
- 26 versions live n'ont pas de fichier local portant exactement la même version/nom.
- Plusieurs migrations ont des noms proches mais des horodatages différents ; le lot local contient aussi `20261214123000_cancel_own_pending_alliance_join_request.sql`, absent de l'historique live.
- Cette comparaison exacte ne prouve pas à elle seule que les changements SQL manquent : certains peuvent avoir été appliqués sous un autre horodatage/nom ou regroupés.

Décision : ne pas appliquer automatiquement les migrations en attente et ne pas réinitialiser l'historique. Il faut comparer le contenu de chaque paire, les définitions live et les migrations locales, puis produire un plan de réconciliation non destructif avant tout déploiement.

## Sources de preuve
- Catalogue live PostgreSQL : définitions des fonctions privées/public, contraintes et politiques RLS.
- Supabase Storage : bucket, politiques Storage et comptage agrégé des objets.
- Supabase migrations : liste live et répertoire Git de la branche cible.
- Documentation Supabase Storage Access Control et Resumable Uploads : règles INSERT vs upsert et comportement TUS.

## Bilan
- Lot 439 : problèmes d'idempotence d'invitation et d'adhésion unique globale confirmés.
- Lot 440 : configuration du bucket cohérente avec l'upload sans upsert ; aucune archive réelle disponible pour valider la restauration.
- Dérive des migrations : réconciliation obligatoire avant correction serveur.
- Aucun changement de données ou de configuration distante effectué.
