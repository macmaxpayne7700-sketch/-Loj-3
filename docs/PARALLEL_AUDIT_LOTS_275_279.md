# Lots 275 à 279 — FCM, notifications et changement de compte

Branche : `android/rebuild-from-main`
HEAD de départ : `c32577b474823f5f5566da0895fe68bd60341242`
Fichiers contrôlés : `FcmMessagingService.kt`, `AlliancePushVisibility.kt`, `SupabaseAuthRepository.kt`, `send-alliance-push/index.ts`, migration `20261214094700_grant_notification_read_at_update.sql`.
Audit statique ; aucun déploiement Edge Function, aucune migration appliquée, aucun test exécuté.

## Lot 275 — contenu des notifications push
**ÉTAT : PAYLOAD SANS CONTENU PRÉSENT.**

La fonction Edge transmet uniquement :
- `recipient_user_id) ;
- `message_id) ;
- `screen = alliance_notifications).

Aucun titre, texte, corps ou catégorie d'annonce n'est envoyé dans FCM. Le téléphone affiche un texte générique localisé et ouvre l'inbox Alliance. Cette protection évite de révéler le texte d'une annonce si l'utilisateur quitte l'alliance entre vérification serveur et livraison.

**À CONSERVER :** ne jamais remettre le texte d'annonce dans le payload push. L'inbox protégée par RLS reste la seule source du contenu.

## Lot 276 — contrôle de destinataire côté Android
**ÉTAT : GARDE-FOU PRÉSENT.**

`shouldDisplayAlliancePush()` exige :
- permission de notification ;
- utilisateur actuellement connecté ;
- destinataire non vide ;
- correspondance exacte activeUserId = recipientUserId ;
- messageId non vide.

Le service vérifie la session actuelle avant d'afficher et ouvre l'écran Alliance avec l'identifiant du message.

**À VALIDER :** notifications retardées après logout, changement de compte, permission révoquée et installation partagée entre plusieurs comptes.

## Lot 277 — contrôle serveur et membres actifs
**ÉTAT : CONTRÔLES PRÉSENTS ; COURSE RÉSIDUELLE ACCEPTÉE PAR CONCEPTION.**

La fonction Edge :
- authentifie l'appelant via `auth.getUser` ;
- vérifie que l'annonce appartient à l'appelant ;
- vérifie son rang R4/R5 courant ;
- récupère les destinataires des notifications liées au message ;
- recontrôle que les destinataires sont encore membres actifs de l'alliance ;
- ne sélectionne que les jetons des membres actifs ;
- retire un jeton seulement si FCM retourne explicitement `UNREGISTERED`.

Il subsiste une petite fenêtre entre la vérification d'appartenance et la livraison FCM. Le payload sans contenu et le contrôle Android limitent l'impact ; l'accès au contenu reste contrôlé par RLS dans l'inbox.

## Lot 278 — synchronisation et retrait des jetons
**ÉTAT : MUTEX ET CONTRÔLES DE SESSION PRÉSENTS.**

- Synchronisation de jeton uniquement si Firebase est configuré, permission accordée et session active.
- Réinscription vérifie de nouveau la permission et la session.
- Identifiant d'installation persistant.
- Repository sérialise enregistrement FCM et logout avec le même mutex.
- Logout tente le retrait du jeton et efface la session locale par commit durable, même si la révocation distante échoue.

**À VALIDER :** deux comptes successifs sur le même appareil, token refresh simultané avec logout, changement de permission et échec réseau du retrait distant. Le nettoyage distant est best-effort et doit être vérifié par test.

## Lot 279 — langues, déploiement et autorisation inbox
**ÉTAT : PARTIEL / DÉPLOIEMENT NON CONFIRMÉ.**

- Les libellés de secours FCM couvrent FR/EN/DE/TR/RU/ZH ; les autres codes retombent en français.
- La migration `20261214094700_grant_notification_read_at_update.sql` accorde seulement UPDATE sur la colonne `read_at` au rôle authenticated ; les politiques SELECT/UPDATE existantes continuent de borner les lignes.
- Le code source Edge existe, mais son déploiement distant et la présence de `FIREBASE_SERVICE_ACCOUNT_JSON` n'ont pas été vérifiés dans ce lot.

**À FAIRE :** traduire les notifications IT/JA/KO quand l'interface sera étendue ; vérifier RLS et privilèges effectifs ; confirmer le déploiement et la configuration Firebase avant d'annoncer les push comme opérationnels. Ne pas appliquer la migration ou déployer la fonction sans vérification de l'état distant.

## Prochaine vague
- 280–284 : préparer corrections applicatives à faible risque (inbox commit, génération de requête Alliance, contrôles UI).
- 285–289 : état exact des validations et des migrations distantes, sans lancer de tests finaux.
- 290–294 : inventaire consolidé des fonctions prêtes, incomplètes et bloquées avant K/N.

Aucun jeton, compte, message, profil ou donnée Supabase modifié. `main` intacte. Aucun test/build/Actions/APK.
