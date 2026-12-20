# Audit lots 4613–4632 — cycle de vie des invitations et demandes d'adhésion

Date : 2026-12-17  
Branche : `android/rebuild-from-main`  
Périmètre : demandes en attente, annulation, expiration, capacité, consommation d'invitations et cohérence des rôles.

## Résumé

Audit en lecture seule du Supabase actif et du code Android. Aucune modification du code ni de la base n'a été effectuée.

Constats :
1. **Défaut de déploiement confirmé :** Android appelle `cancel_my_alliance_join_request`, et une migration locale définit cette RPC, mais la fonction est absente du Supabase actif et sa migration `20261214123000` ne figure pas dans l'historique live. L'annulation échouera donc sur l'environnement actuellement inspecté tant que cette migration n'est pas appliquée.
2. Les invitations expirent après 7 jours, mais aucune tâche de nettoyage automatique n'a été identifiée ; les invitations expirées restent stockées. Le projet live ne présente pas l'extension `pg_cron`.
3. Les demandes d'adhésion n'ont pas de date d'expiration métier ni de limite d'âge ; seul un index partiel garantit une demande `pending` par couple alliance/utilisateur.
4. Le plafond de 105 existe sur `max_uses` d'une invitation, mais aucune contrainte ni vérification serveur ne limite à 105 le nombre de membres d'une alliance.
5. Les validations de demande et l'acceptation d'invitation ont des faiblesses déjà reliées à l'audit précédent : absence de vérification globale d'appartenance, et consommation d'une utilisation d'invitation même si l'adhésion existe déjà.

## 1. Annulation d'une demande — migration non déployée

Dans Android, `SupabaseAuthRepository.cancelMyAllianceJoinRequest` appelle la RPC `cancel_my_alliance_join_request`. La liste blanche des RPC autorisées contient également ce nom.

Le dépôt contient `supabase/migrations/20261214123000_cancel_own_pending_alliance_join_request.sql`. Cette migration définit :
- une fonction privée `SECURITY DEFINER` ;
- une recherche de la demande par identifiant ET `auth.uid()` ;
- un verrou `FOR UPDATE` ;
- une suppression uniquement si le statut est encore `pending` ;
- un retour `false` si la demande n'existe plus ou a déjà été examinée ;
- un wrapper public avec exécution réservée à `authenticated`.

Ce mécanisme est cohérent pour sérialiser annulation et approbation/rejet. **Mais la requête sur Supabase live ne trouve ni cette fonction ni la version de migration `20261214123000` dans `supabase_migrations.schema_migrations`.** Il s'agit donc d'un décalage entre le code/migration du dépôt et l'environnement de production inspecté. L'action Android ne peut pas fonctionner tant que la migration n'a pas été déployée selon une procédure de réconciliation sûre.

## 2. Invitations : expiration et consommation

Schéma live :
- `expires_at` non nul, valeur par défaut `now() + 7 days` ;
- `max_uses` entre 1 et 105 ;
- `uses` avec minimum 0 ;
- `token_hash` unique ;
- aucun champ `revoked_at` ou statut de révocation.

La fonction d'acceptation filtre les invitations non expirées et non épuisées, puis verrouille la ligne de l'invitation. Le verrou protège le compteur contre deux acceptations simultanées du même code.

Limites :
- aucune révocation explicite n'est disponible ;
- les invitations expirées ne sont pas supprimées automatiquement ;
- l'acceptation incrémente `uses` même si l'insertion d'adhésion est ignorée par `ON CONFLICT DO NOTHING` ;
- l'acceptation ne vérifie pas l'appartenance du compte à une autre alliance (déjà documenté au groupe 4573–4592).

Données agrégées observées : 2 invitations présentes, toutes deux expirées, aucune utilisable. Aucune valeur de jeton ni donnée personnelle n'a été extraite.

## 3. Demandes d'adhésion : durée de vie et unicité

Le schéma ne contient ni `expires_at` ni champ d'annulation/archivage. Les statuts permis sont uniquement `pending`, `approved`, `rejected`.

Un index unique partiel impose une seule demande en attente par utilisateur et alliance :
`UNIQUE (alliance_id, user_id) WHERE status = 'pending'`.

Il n'empêche pas un utilisateur de déposer des demandes en attente dans plusieurs alliances différentes. La fonction de soumission réactualise la demande en attente existante pour la même alliance, mais n'applique aucune expiration automatique.

La fonction d'approbation verrouille la demande, vérifie son statut et les droits R4/R5, puis insère l'adhésion. Elle ne contrôle pas les autres appartenances du compte et marque la demande `approved` même si l'insertion est ignorée par conflit. Cette anomalie est cohérente avec le défaut d'appartenance globale déjà recensé.

Données agrégées live : une demande, déjà approuvée ; aucune demande en attente. Aucun détail nominatif n'a été consulté.

## 4. Capacité de l'alliance

Le nombre 105 est une limite du nombre d'utilisations d'un code d'invitation, pas une limite du nombre de membres.

La table `alliance_members` ne présente pas de contrainte de capacité. Les fonctions d'acceptation d'invitation et d'approbation de demande ne comptent pas les membres avant insertion. Aucun verrou de capacité commun n'a été identifié.

L'état actuel agrégé comporte une alliance et aucune alliance à 105 membres ou plus. Cela ne prouve pas qu'une capacité soit garantie en cas de requêtes concurrentes.

Si la limite métier de 105 membres doit être imposée, il faudra un contrôle serveur transactionnel commun à l'acceptation d'invitation et à l'approbation de demande, avec verrouillage de la ligne alliance et tests de concurrence.

## 5. Rôles demandés et rôles accordés

La soumission autorise les valeurs demandées R1 à R5. La validation vérifie la valeur de rang accordée, et seul le propriétaire courant peut attribuer R5 via la demande. Le rang demandé n'est donc pas automatiquement accordé : le rang effectif est fourni par l'officier lors de l'approbation.

Cependant, les demandes peuvent rester en attente sans limite de temps et plusieurs demandes distinctes d'un même compte peuvent exister dans plusieurs alliances. La correction globale d'appartenance unique doit être appliquée dans les fonctions de soumission, approbation et acceptation, avec le même verrou par utilisateur.

## 6. Plan de correction

1. Réconcilier l'historique des migrations avant de déployer la migration locale d'annulation manquante.
2. Ajouter un mécanisme explicite de révocation d'invitation, avec verrou sur la ligne et contrôle R4/R5.
3. Définir une politique de durée de vie des demandes (expiration ou archivage), sans supprimer prématurément l'historique utile.
4. Corriger l'acceptation idempotente pour ne consommer une utilisation que lorsqu'une nouvelle adhésion est réellement créée.
5. Appliquer le contrôle d'appartenance globale et la sérialisation par utilisateur aux demandes, approbations et acceptations.
6. Si 105 est la capacité réelle de l'alliance, la faire respecter côté serveur avec un verrou commun aux deux chemins d'entrée ; ne pas confondre capacité et nombre d'utilisations d'un code.
7. Ajouter des tests SQL de concurrence, d'expiration, d'annulation/approbation simultanées, de révocation et de capacité, puis les tests Android correspondants.

## 7. État d'exécution

- Supabase : lecture seule ; aucune donnée modifiée.
- Migrations : aucune créée, modifiée ou appliquée.
- Android : aucun fichier modifié.
- Tests, lint, compilation, build, APK et GitHub Actions : non lancés, conformément à la consigne d'attendre la fin des audits.
- Les constats live sont ceux de l'environnement consulté le 17 décembre 2026 et devront être revalidés avant correction.
