# Lots 95–99 — Coach tactique et cycle de vie Alliance

Branche : `android/rebuild-from-main`.
Audit statique du code courant. Aucun build, test, workflow Actions, APK ou déploiement lancé. Aucune donnée utilisateur ou de production modifiée.

## Lot 95 — validation du ratio Ada en Trial Cage
- **FAIT / CODE EXISTANT** : le serveur n'autorise le ratio leader 1/9/90 que si Ada figure dans le roster, n'est pas marquée incertaine et possède une compétence renseignée avec niveau et description.
- **ÉCART CONFIRMÉ** : la preuve de compétence repose sur une expression régulière générique (attaque, dégâts, offensif, défense ennemie, etc.) appliquée au nom + description de n'importe quelle compétence d'Ada. Cela ne prouve ni l'identité de la compétence de guerre attendue, ni son niveau minimum, ni que son bonus précis s'applique à Trial Cage.
- **À FAIRE** : identifier la compétence exacte depuis une référence fiable/une capture confirmée, puis comparer un identifiant ou nom canonique + niveau minimal + description attendue. Tant que cette référence n'est pas validée, ne pas autoriser automatiquement l'exception 1/9/90.
- **NON MODIFIÉ** : pas de changement arbitraire de compétence ou de ratio sans preuve de jeu.

## Lot 96 — Coach Tumulte et séparation des missions
- **FAIT / CODE EXISTANT** : les positions garrison, reinforcement et turret sont séparées côté serveur. Les consignes distinguent la garnison de sa propre prison, le renfort d'un allié et les deux tourelles. Le serveur interdit un ratio structuré pour Tumulte et indique qu'aucun ratio universel n'est confirmé.
- **FAIT / GARDE-FOU** : les héros/robots recommandés sont limités au roster fourni ; les héros incertains ne peuvent pas entrer dans la composition principale. Le bonus Minyeon & Taehun est conditionné à la possession et à la compétence confirmée.
- **À FAIRE** : valider sur captures et rapports de combat les affectations par vague, les compétences réellement transmissibles en renfort et la stratégie des tourelles. Ne pas inventer de ratios ni transposer Cage.
- **NON MODIFIÉ** : aucune formule de ratio Tumulte ajoutée.

## Lot 97 — départ volontaire d'un membre Alliance
- **ÉCART CONFIRMÉ** : `SupabaseAuthRepository` expose création, invitation, adhésion, demandes, gestion de rang, transfert R5 et annonces, mais aucune méthode `leaveAlliance` ou RPC correspondante.
- **ÉCART CONFIRMÉ** : l'écran Alliance permet de retirer un membre du roster local uniquement ; ce bouton ne retire pas le membre de `alliance_members` côté cloud.
- **À FAIRE** : concevoir une RPC transactionnelle de départ avec contrôle `auth.uid()`, verrouillage de l'alliance, annulation ciblée des demandes/invitations en attente et politique explicite du dernier R5. Un R5 ne doit pas pouvoir laisser une alliance sans transfert préalable.
- **PRÉCAUTION** : ne jamais remplacer cette opération par un DELETE REST depuis Android.

## Lot 98 — exclusion d'un membre par R4/R5
- **ÉCART CONFIRMÉ** : aucun `removeAllianceMember` ni contrôle UI d'exclusion cloud trouvé dans le dépôt inspecté.
- **FAIT / GARDE-FOU EXISTANT** : les rangs effectifs passent par RPC ; le transfert R5 verrouille la ligne de l'alliance, vérifie le R5 courant et exige une cible R4. Les permissions UI reposent sur le rang cloud confirmé.
- **À FAIRE** : spécifier les autorisations d'exclusion (R5 seul ou R4/R5 selon cible), interdire l'auto-exclusion R5 sans succession, protéger le dernier R5, et définir le sort des invitations/demandes en attente. L'opération doit être atomique et contrôlée côté serveur.
- **NON MODIFIÉ** : aucune fonction de suppression de membre créée avant validation complète des règles métier et des clés étrangères concernées.

## Lot 99 — couverture de tests et critères d'acceptation
- **FAIT / CODE EXISTANT** : tests unitaires des permissions Alliance couvrent membres ordinaires, R4, R5 et développeur.
- **ÉCART DE COUVERTURE** : aucun test dédié repéré pour départ/exclusion cloud (fonctions absentes), concurrence de deux opérations de départ/transfert, dernier R5, nettoyage des demandes/invitations, ni validation exacte de la compétence Ada.
- **À FAIRE** : tests RPC transactionnels avec deux sessions distinctes et scénarios de concurrence ; tests Android confirmant que le retrait local ne prétend jamais supprimer un membre cloud ; tests Coach sur compétence Ada exacte, niveau insuffisant, compétence non-guerre, description générique et donnée incertaine.
- **BLOQUÉ** : tests intégrés dépendants d'un environnement de test Supabase isolé et d'un corpus de compétences Ada validé. Aucun test n'a été exécuté dans ce lot.

## Bilan
- **AUDITÉ NON MODIFIÉ** : lots 95–99.
- **FAIT / CONFIRMÉ PAR LECTURE** : séparation des rôles Tumulte ; absence des opérations cloud départ/exclusion ; garde Ada trop permissif ; permissions UI fondées sur le rang cloud.
- **À FAIRE** : sécuriser la condition Ada, concevoir départ/exclusion transactionnels, ajouter tests serveur et UI.
- **AUCUNE ACTION DESTRUCTIVE** : aucun membre, compte, profil, archive, capture, secret ou token supprimé ou modifié.
