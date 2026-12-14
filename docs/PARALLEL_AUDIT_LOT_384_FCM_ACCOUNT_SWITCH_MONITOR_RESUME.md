# Lot 384 — audit croisé FCM, changement de compte et reprise du service

Date : 2026-12-14  
Branche : `android/rebuild-from-main`  
Base contrôlée : `89dd6979813419f2d2669648228288720dbbb123`

## Périmètre relu

- `service/FcmMessagingService.kt`
- `data/SupabaseAuthRepository.kt` (inscription et retrait du jeton FCM)
- `MainActivity.kt` (synchronisation au retour au premier plan et navigation depuis notification)
- `service/GameForegroundMonitorService.kt`
- `AndroidManifest.xml`
- tests existants `FcmMessagingServiceTest` et `AllianceNotificationNavigationTest`

## Résultats confirmés

1. **Inscription FCM liée à la session réelle** : `registerFcmToken` recharge la session avant d'envoyer le `user_id`, au lieu de réutiliser seulement le compte lu par l'appelant.
2. **Sérialisation inscription / déconnexion** : l'inscription du jeton et le nettoyage lors du `signOut` utilisent le même `fcmTokenMutex`. Cela réduit le risque qu'une inscription tardive réassocie l'installation après la déconnexion.
3. **Filtrage destinataire côté appareil** : `onMessageReceived` vérifie la session active, le `recipient_user_id`, l'autorisation de notification et la présence d'un identifiant de message avant d'afficher la notification. Le texte de l'annonce n'est pas transporté dans le push.
4. **Retour au premier plan** : `MainActivity.onResume` relance la synchronisation du jeton ; l'opération est conditionnée à Firebase, à l'autorisation Android et à une session authentifiée.
5. **Reprise du détecteur** : le service renvoie `START_STICKY` seulement lorsqu'il surveille effectivement. Lors d'une recréation avec intent nul, il revalide Usage Access avant de redémarrer. Une permission absente entraîne l'arrêt propre et la suppression de la notification persistante.
6. **Arrêt / capture ponctuelle** : les chemins d'arrêt annulent la surveillance, libèrent les ressources MediaProjection et retirent la notification d'analyse. Les tests de navigation existants couvrent le caractère explicite de l'intent de notification.

## Limites restantes — à conserver pour la validation sur appareils

- Les tests présents sont des tests unitaires ciblés ; ils ne prouvent pas le comportement réel des notifications sur Android 13 à 16, les restrictions constructeur, ni la reprise après destruction forcée du processus.
- La révocation de POST_NOTIFICATIONS, la désactivation du canal par l'utilisateur, le changement de compte pendant une requête réseau et la livraison FCM hors ligne doivent encore être exercés sur appareil avec deux comptes de test.
- Aucun changement de code n'est justifié par cette relecture statique : les protections de synchronisation et de destinataire sont déjà présentes. Ne pas ajouter de logique spéculative qui pourrait perturber l'association des comptes.
- Le comportement distant Supabase/FCM n'a pas été modifié ni retesté.

## Statut

Audit statique terminé ; aucun défaut certain nouveau identifié dans ce périmètre. Tests non exécutés. Aucun build, workflow GitHub Actions, APK ou changement Supabase effectué. Les scénarios appareil restent dans le lot K (validation finale).
