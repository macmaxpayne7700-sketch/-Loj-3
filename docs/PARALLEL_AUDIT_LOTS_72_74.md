# Lots 72–74 — confidentialité FCM et réduction des données (14/12/2026)

Branche : `android/rebuild-from-main`
Périmètre : code Android et Edge Function. Modifications écrites, tests non exécutés. Aucun déploiement Edge.

## Lot 72 — contenu confidentiel dans le push (P5.5/P5.7)
**FAIT — CORRECTION DE CODE ÉCRITE.**
- Défaut : le serveur vérifiait l'appartenance, puis envoyait le titre et le corps de l'annonce dans le payload FCM. Un membre pouvait quitter l'alliance entre la vérification et la livraison externe ; le contenu pouvait alors apparaître sur son appareil malgré la protection RLS de l'inbox.
- Le payload FCM ne transporte désormais que `recipient_user_id`, `message_id` et `screen`. Aucun titre, corps ni catégorie d'annonce n'est envoyé.
- Android exige désormais un `message_id` valide pour afficher le signal, vérifie toujours la correspondance du compte actif et affiche un texte générique localisé selon la langue du profil. Le clic ouvre l'inbox ; le texte réel reste accessible uniquement par le chemin Supabase protégé par RLS.
- Le contrôle d'appartenance peut encore être dépassé par un départ pendant l'envoi, mais cette course ne divulgue plus le texte de l'annonce dans la notification push.
- **À TESTER au lot K :** payload sans contenu, compte différent, déconnexion, permission refusée, annonce accessible à un membre actif et inaccessible après départ.

## Lot 73 — minimisation des données de destinataires
**FAIT — CORRECTION DE CODE ÉCRITE.**
- L'Edge Function ne sélectionne plus que `recipient_user_id` dans `alliance_member_notifications` pour préparer la diffusion. Elle ne lit plus titre/corps/catégorie pour les pousser.
- Le filtrage d'appartenance active et le nettoyage ciblé des jetons FCM explicitement invalides restent inchangés.
- Les libellés locaux couvrent les six langues actives de l'application ; IT/JA/KO restent une tâche de localisation complète déjà inscrite dans le registre.

## Lot 74 — déploiement et validation distante
**BLOQUÉ — CODE MODIFIÉ, NON DÉPLOYÉ.**
- L'inventaire Supabase retournait zéro Edge Function déployée.
- Le code source a été modifié dans le dépôt, mais n'a pas été déployé ; la configuration `FIREBASE_SERVICE_ACCOUNT_JSON` n'est pas vérifiée. Ne pas annoncer le push comme opérationnel.
- **À FAIRE :** confirmer le secret Firebase côté projet, déployer la fonction, puis exécuter des tests de bout en bout avec comptes de test.
- Aucun secret n'a été lu/modifié et aucun déploiement n'a été lancé.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/service/FcmMessagingService.kt`
- `android/app/src/main/java/com/landsofjail/assistant/service/AlliancePushVisibility.kt`
- `android/app/src/test/java/com/landsofjail/assistant/service/FcmMessagingServiceTest.kt`
- `android/app/src/test/java/com/landsofjail/assistant/service/AlliancePushVisibilityTest.kt`
- `supabase/functions/send-alliance-push/index.ts`

## Bilan
- **FAIT :** contenu d'annonce retiré des push ; texte générique local ; sélection serveur réduite au seul identifiant destinataire.
- **ÉCRIT NON EXÉCUTÉ :** tests unitaires/Edge et vérifications de bout en bout.
- **BLOQUÉ :** déploiement Edge en attente de confirmation du secret Firebase.
- **NON EXÉCUTÉ :** build, Actions, APK, tests appareil.
- **NON MODIFIÉ :** données joueurs, comptes, sauvegardes, jetons et secrets.
- Lots K (tests finaux) et N (APK final) restent réservés.
