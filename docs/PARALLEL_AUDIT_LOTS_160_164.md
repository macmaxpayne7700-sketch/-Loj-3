# Lots 160–164 — Alliance, rôles, adhésions et notifications

Branche : `android/rebuild-from-main`  
Méthode : audit statique du modèle, écran Alliance, dépôt Supabase Android, Edge Function et migrations locales. Aucune migration appliquée à Supabase.

## Lot 160 — rang du profil local versus rang serveur

- **FAIT / CONFIRMÉ** : l'écran permet de modifier le rang de `workspace.ownProfile`, puis de l'enregistrer comme profil local. Ce sélecteur n'accorde pas de privilège cloud.
- **GARDE-FOU** : les permissions de gestion sont calculées depuis `fetchMyAllianceRank`, c'est-à-dire le rang serveur confirmé, et non depuis le rang local.
- **CORRECTIF UI FAIT** : libellé clarifié en « Rang du profil local » (et traductions) pour éviter de confondre l'information personnelle affichée avec le rang effectif de l'alliance.
- **À FAIRE** : contrôle sur appareil que le rang serveur reste visuellement distinct du rang local et que les actions privilégiées restent désactivées en cas d'échec réseau.

## Lot 161 — permissions de gestion

- **FAIT / CONFIRMÉ** : R4/R5 serveur peuvent gérer les demandes et le contenu autorisé ; seuls R5, ou développeur de l'application vérifié côté serveur et rangé R4, peuvent gérer les rangs et messages sensibles.
- **FAIT / CONFIRMÉ** : l'écran remet les permissions à zéro lors du changement d'alliance/compte, puis recharge le rang serveur. En cas d'échec de vérification, aucune permission n'est accordée.
- **FAIT / CONFIRMÉ** : les RPC de changement de rang revérifient l'utilisateur authentifié, l'appartenance, le rang du demandeur et du membre cible dans une transaction qui verrouille l'alliance.
- **À FAIRE** : tests instrumentés de changement de compte pendant le chargement, de rang retiré en cours d'écran et d'échec réseau après une action.

## Lot 162 — quitter une alliance et exclure un membre

- **ÉCART CONFIRMÉ / NON IMPLÉMENTÉ** : aucune méthode Android `leaveAlliance` ou `removeAllianceMember` n'existe dans le dépôt Supabase Android ; l'écran Alliance ne présente pas d'action pour quitter soi-même ou exclure un membre.
- **CONSÉQUENCE** : le joueur ne dispose pas encore du parcours applicatif complet pour quitter une alliance. Les officiers peuvent modifier les rangs, mais pas retirer un membre via une action dédiée.
- **À FAIRE** : RPC transactionnelles distinctes : départ volontaire (R5 obligé de transférer la direction avant de partir) et exclusion par R5/développeur autorisé (interdire l'auto-exclusion et l'exclusion directe du R5). Ajouter confirmation explicite, journalisation et tests de concurrence/dernier R5.
- **PRÉCAUTION** : ne pas supprimer les notifications historiques, les jetons FCM de compte ni les profils joueur lors d'un départ/exclusion. Le jeton FCM est lié à l'installation/compte, pas à une seule alliance.

## Lot 163 — transfert de direction R5

- **FAIT / CONFIRMÉ** : le transfert est réalisé par RPC transactionnelle : verrou de l'alliance, vérification que le demandeur est le R5 courant, vérification que la cible est R4, changement des rangs et mise à jour de `alliances.created_by`.
- **FAIT / CONFIRMÉ** : l'acceptation d'une demande ne peut pas attribuer directement R5 ; une demande R5 est admise comme R4, puis le R5 courant effectue le transfert.
- **À FAIRE** : tests SQL d'appels simultanés, cible quittant l'alliance pendant la demande, R5 changé entre affichage et confirmation, et vérification qu'une alliance conserve exactement un R5 après chaque transaction.

## Lot 164 — notifications Alliance

- **FAIT / CONFIRMÉ** : l'Edge Function vérifie l'identité de l'auteur, son rang R4/R5, l'appartenance active des destinataires et l'existence de jetons d'installation.
- **FAIT / GARDE-FOU** : le push ne contient ni titre ni corps d'annonce ; il ne transporte que l'identifiant du message, le destinataire et l'écran à ouvrir. Le contenu reste dans l'inbox protégée par RLS.
- **RISQUE RÉSIDUEL** : l'appartenance est relue avant l'envoi FCM, mais une sortie d'alliance peut encore survenir entre cette vérification et la livraison ; le push reste générique et ne révèle donc pas le texte.
- **BLOQUÉ / EXÉCUTION** : déploiement effectif de l'Edge Function et présence du secret Firebase ne sont pas confirmés par cet audit.
- **À FAIRE** : tests de changement d'appartenance pendant l'envoi, test de changement de compte sur le même appareil, puis contrôle de déploiement/secret dans le Dashboard sans afficher ni copier de valeur secrète.

## Bilan opérationnel

- **FAIT / CODE MODIFIÉ** : libellé du rang local clarifié dans l'écran Alliance (commit `2a6f837`).
- **FAIT / AUDITÉ** : permissions cloud dérivées du rang serveur ; transfert R5 transactionnel ; notifications génériques et contrôlées côté serveur.
- **ÉCART PRIORITAIRE À FAIRE** : départ volontaire et exclusion d'un membre, avec règles strictes de conservation des données et des jetons.
- **NON EXÉCUTÉS** : tests, compilation, workflow Actions et APK.
- Aucune migration Supabase appliquée ; aucun membre, profil, message, token, compte ou donnée n'a été supprimé ou modifié.
