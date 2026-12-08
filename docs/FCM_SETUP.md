# Notifications push FCM — configuration

Le centre de notifications Supabase reste la source durable. FCM ne transporte qu'une alerte avec le titre, le texte et l'identifiant du message ; l'application relit ensuite la boîte de réception protégée par RLS.

## Firebase Android

1. Créer ou sélectionner un projet Firebase et ajouter une application Android dont le package est exactement `com.landsofjail.assistant`.
2. Télécharger `google-services.json` et le placer dans `android/app/google-services.json`. Ce fichier de configuration n'est pas commité.
3. Activer Firebase Cloud Messaging et vérifier que l'application cible dispose de Google Play Services.
4. Le plugin Google Services et FCM sont activés automatiquement par Gradle uniquement si le fichier de configuration existe.

## Supabase

1. Appliquer la migration `20261208110000_alliance_push_tokens.sql`.
2. Déployer l'Edge Function `send-alliance-push` avec la vérification JWT activée.
3. Dans les secrets Edge Functions, ajouter `FIREBASE_SERVICE_ACCOUNT_JSON` avec le JSON complet d'un compte de service Firebase autorisé à envoyer des messages FCM. Ne jamais le placer dans Git, dans Android, ni dans les variables BuildConfig.
4. Le service utilise les clés Supabase injectées par la plateforme ; aucune clé service_role ne doit être copiée dans l'application.

## Sécurité et comportement

- Chaque utilisateur ne peut enregistrer, consulter, modifier ou supprimer que ses propres jetons FCM.
- L'Edge Function vérifie le JWT, l'auteur du message, le rang R4/R5 et l'existence des notifications destinataires créées par la RPC sécurisée.
- Aucun push n'est émis pour un message réservé aux officiers.
- La boîte de réception reste persistante même si l'appareil est hors ligne ou si les notifications sont refusées.
- Les jetons FCM invalides sont supprimés après une réponse FCM `UNREGISTERED`.
- Android 13+ demande l'autorisation au moment où l'utilisateur active les notifications ; un refus ne bloque pas l'application.

## Activation finale

Le déploiement serveur et l'essai réel nécessitent le projet Firebase et son compte de service. Aucun secret Firebase n'est fourni ni commité par ce changement.
