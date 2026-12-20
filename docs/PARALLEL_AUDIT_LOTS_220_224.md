# Lots 220 à 224 — Alliance : RPC, départ, exclusion et succession R5

Branche : `android/rebuild-from-main`
HEAD de départ : `3090e211e007f653f0391c5ffde6c5d77632c541`
Périmètre : lecture des migrations Alliance présentes dans le dépôt. Aucune connexion/écriture Supabase, aucune migration appliquée.

## Lot 220 — création d'alliance et succession R5
**ÉTAT : RPC DE CRÉATION ET TRANSFERT PRÉSENTS ; TESTS/ÉTAT DISTANT À VALIDER.**

Migrations examinées :
- `20261123192933_alliance_r5_registration_and_transfer.sql`
- `20261123193130_alliance_r5_transfer_current_rank.sql`

Constats :
- Création R5 : authentification obligatoire, validation serveur du serveur/tag, verrou advisory sur la clé normalisée et contrôle de doublon.
- Transfert : verrou de la ligne `alliances`, vérification que l'appelant est le R5 courant et que la cible est déjà R4 ; changement des rangs et de `created_by` dans une transaction SQL.
- La migration suivante corrige le contrôle historique basé sur `created_by` : c'est le rang R5 courant qui autorise le transfert.
- L'approbation d'une demande limite le rang aux R1–R4 ; R5 doit être attribué via transfert.

**À FAIRE :** tests transactionnels concurrentiels, données historiques avec plusieurs R5/aucun R5, cible devenue inactive, et confirmation que le modèle `created_by` reste cohérent avec le membre R5. Ne pas appliquer de migration sans réconciliation de l'historique distant.

## Lot 221 — annulation d'une demande d'adhésion
**ÉTAT : MIGRATION ÉCRITE, NON APPLIQUÉE AU DISTANT.**

Migration : `20261214123000_cancel_own_pending_alliance_join_request.sql`.
- La fonction ne sélectionne que la demande appartenant à `auth.uid()`.
- Elle verrouille la demande, refuse les statuts non pending et supprime uniquement la ligne encore pending.
- La suppression est protégée par les mêmes conditions dans le DELETE.
- La fonction privée utilise `SECURITY DEFINER`, `search_path = ''`, noms de tables qualifiés et vérification d'identité ; la fonction publique est un wrapper SQL invoker et les privilèges sont restreints à authenticated.

**À FAIRE :** vérifier l'état distant et les privilèges effectifs, tests annulation contre approbation/refus concurrents, utilisateur non propriétaire, demande déjà traitée et ID inexistant. Ne pas supposer que le fichier Git correspond à la migration distante appliquée.

## Lot 222 — départ volontaire d'une alliance
**ÉTAT : ABSENT DANS LES FICHIERS RPC EXAMINÉS / À DÉVELOPPER.**

Aucun parcours transactionnel de départ volontaire n'est identifié dans les migrations ciblées. Il manque une décision métier avant de coder :
- R1–R3 : départ libre ou conditions supplémentaires ?
- R4 : départ autorisé si un R5 reste ?
- R5 : transfert obligatoire à un R4 actif avant départ ?
- dernier membre : suppression d'alliance autorisée ou blocage ?
- demandes et invitations en attente : annulation, maintien ou clôture ?
- historique : conserver un événement de départ ou supprimer l'appartenance sans historique ?

**À FAIRE :** spécifier les règles avec cas R1 à R5, dernier membre et concurrence ; ensuite seulement concevoir une RPC transactionnelle avec verrou alliance et validation du rang courant.

## Lot 223 — exclusion par un R5
**ÉTAT : ABSENT DANS LES FICHIERS RPC EXAMINÉS / À DÉVELOPPER.**

Le changement de rang et le transfert R5 existent, mais le parcours d'exclusion d'un membre n'est pas fourni par ces migrations.
Règles indispensables :
- R5 seul autorisé à exclure (si c'est la règle retenue) ;
- impossible de s'exclure soi-même via cette action ;
- impossible d'exclure le R5 courant ;
- la cible doit être membre actif de cette alliance ;
- verrou transactionnel et revalidation des rangs ;
- empêcher les doubles exclusions et les courses avec départ/transfert ;
- ne jamais supprimer profil joueur, sauvegardes, captures, compte ou jeton FCM.

**À FAIRE :** définir la politique d'accès et les effets secondaires, puis tests RLS/RPC et concurrence. Le retrait local du roster ne vaut pas exclusion cloud.

## Lot 224 — historique, notifications et réconciliation des migrations
**ÉTAT : DÉCISION OU CONTRÔLE DISTANT MANQUANT.**

- La suppression d'une demande pending est destructive pour cette ligne ; aucune conservation d'un statut « cancelled » n'est faite par la migration d'annulation actuelle.
- Les effets sur notifications et historique doivent être décidés séparément ; ne pas effacer l'historique par effet de bord.
- Le dépôt contient des migrations anciennes et nouvelles ; l'historique distant a déjà été signalé comme non aligné avec l'arbre local. Un `db push` global est exclu.
- Avant toute application : inventorier les migrations réellement appliquées, comparer schéma/fonctions/GRANT/RLS et examiner les advisors. Aucun changement de production n'est fait dans ce lot.

## Prochaine vague
- 225–229 : routines/minuteries et synchronisation cloud par profil, comparer payload JSON et ZIP complet.
- 230–234 : matrice de parité avec l'ancienne application, parcours Dashboard/Héros/Robots/Ressources.
- 235–239 : OCR robots — contrat de données, anonymisation et plan de corpus ; développement bloqué tant que les captures de référence annotées ne sont pas disponibles.

Aucune migration appliquée, aucune donnée Supabase/joueur modifiée, aucun secret touché. `main` intacte. Lots K et N réservés à la phase finale.
