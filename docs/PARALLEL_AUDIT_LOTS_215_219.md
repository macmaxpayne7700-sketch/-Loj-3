# Lots 215 à 219 — Alliance : audit des courses et états asynchrones

Branche : `android/rebuild-from-main`
HEAD de départ : `37a55a6f0c357fc26dac061e60a0d59ea35cf939`
Fichier principal : `android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt`
Aucun code serveur ou client modifié ; aucun test/build/Actions/APK exécuté.

## Lot 215 — chargement initial par alliance et compte
**ÉTAT : NETTOYAGE PRÉSENT ; PUBLICATION PÉRIMÉTRÉE INCOMPLÈTE À PROUVER.**

Le `LaunchedEffect(linkedAllianceId, cloudUserId)` remet à zéro rang, permissions, roster, messages, demandes, vérifications et notifications avant de charger le nouvel espace. C'est la bonne barrière de départ.

Le chargement initial enchaîne ensuite plusieurs appels : rang, messages, demandes, vérifications, roster, notifications. Les résultats sont écrits directement dans les états Compose. Le comportement de cancellation du repository doit être pris en compte, mais il ne remplace pas un contrôle explicite de la clé d'identité au moment de publier.

**À FAIRE :** clé de chargement immuable composée de `cloudUserId + linkedAllianceId + generation`; avant chaque écriture d'état, vérifier que la clé est toujours courante.

## Lot 216 — actions manuelles hors LaunchedEffect
**ÉTAT : RISQUE CONCRET REPÉRÉ.**

Le fichier contient de nombreux `scope.launch` indépendants du `LaunchedEffect` principal : synchronisation du profil, création d'alliance, acceptation d'invitation, demande/annulation d'adhésion, création de code, publication/épinglage/suppression d'annonce, validation/refus de demandes, rafraîchissement, modification de rang, transfert R5, vérification de profil et lecture de notification.

Ces tâches peuvent survivre à un simple changement de `linkedAllianceId` tant que le composable reste affiché. Plusieurs callbacks écrivent ensuite dans `cloudStatus`, `actionStatus`, `cloudMembers`, `messages`, `permissions` ou d'autres états.

**À FAIRE :** capturer la clé de compte/alliance au lancement et ignorer toute publication UI dont la clé ne correspond plus. Les opérations serveur déjà envoyées doivent rester soumises aux contrôles d'autorisation serveur ; ne pas annuler une action métier en supposant qu'une annulation UI annule la transaction distante.

## Lot 217 — rafraîchissements après action
**ÉTAT : PLUSIEURS RAFRAÎCHISSEMENTS UTILISENT UNE CLÉ CAPTURÉE.**

Après certaines actions, le code recharge le roster, les annonces, les demandes et les vérifications avec `linkedAllianceId` capturé au lancement. Si le lien ou le compte change pendant l'action, la réponse peut repeupler un état désormais associé à une autre identité.

**À FAIRE :** partager le même garde de génération entre action et rafraîchissement. Ne jamais utiliser un ancien `allianceId` pour repeupler les états du nouvel écran. Vérifier également que les retours d'action ne réactivent pas les permissions d'un ancien rang.

## Lot 218 — permissions et changement de rang
**ÉTAT : AUTORITÉ SERVEUR PRÉSENTE, COURSE UI À TESTER.**

Les permissions UI sont calculées depuis le rang cloud et le statut développeur ; le nettoyage initial retire les permissions lors du changement de clé. Le transfert R5 et le changement de rang sont des actions serveur distinctes.

**À FAIRE :** tests où l'utilisateur change d'alliance/compte pendant vérification de rang, modification de rang et transfert R5. La réponse d'un ancien chargement ne doit jamais rétablir les permissions. Le serveur doit continuer à vérifier le rang courant au moment de l'action ; l'état Compose n'est jamais une autorité.

## Lot 219 — matrice de tests déterministes
**ÉTAT : TESTS À AJOUTER, NON EXÉCUTÉS.**

Scénarios :
- chargement alliance A lent, bascule vers B, réponse A arrive en dernier ;
- déconnexion/reconnexion sous un autre userId pendant le chargement ;
- action de publication ou modification de rang en cours puis bascule de compte ;
- transfert R5 lancé puis écran changé : vérifier résultat serveur séparément de la publication UI ;
- rafraîchissement roster après action A qui termine après le chargement B ;
- échec réseau tardif de A : ne pas écraser le statut de B ;
- aucune permission de gestion visible après invalidation de la clé ;
- retour écran et restauration ZIP d'un autre `linkedAllianceId`.

**Critère de réussite :** seules les réponses portant la génération et l'identité actuellement affichées peuvent muter les états UI. Les opérations distantes restent protégées par RLS/RPC et leur résultat doit être présenté séparément si l'utilisateur a changé d'espace.

## Prochaine vague
- 220–224 : audit des RPC/migrations départ et exclusion Alliance, succession R5 et historique.
- 225–229 : audit des routines cloud et des snapshots multi-profils.
- 230–234 : comparaison ancienne app / cible sur Dashboard, héros, robots, ressources et navigation.

Aucune modification de données Supabase, aucune migration appliquée, aucune donnée joueur touchée. `main` intacte. Lots K et N réservés à la phase finale.
