# Groupe 6393–6432 — audit de navigation et d'identité des notifications Android

## Périmètre inspecté
- `android/app/src/main/java/com/landsofjail/assistant/MainActivity.kt`
- `android/app/src/main/java/com/landsofjail/assistant/service/FcmMessagingService.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt`
- `android/app/src/test/java/com/landsofjail/assistant/AllianceNotificationNavigationTest.kt`
- `android/app/src/test/java/com/landsofjail/assistant/service/FcmMessagingServiceTest.kt`

## Défaut fonctionnel confirmé : l'identifiant de notification est perdu avant la navigation
Le service FCM place `alliance_message_id` dans l'intent de `MainActivity`. `MainActivity.handleAllianceNotificationIntent` lit cet identifiant mais n'en conserve que le résultat booléen de validation, en incrémentant `allianceNotificationRequestCount`.

Dans `LandsOfJailApp.kt`, le seul consommateur de ce compteur bascule `currentTab` sur `AssistantTab.ALLIANCE`. L'identifiant du message ne traverse donc jamais la frontière Activity → UI et la vue Alliance ne peut pas cibler l'annonce correspondante. Le clic sur une notification ouvre l'espace Alliance, mais ne permet pas de retrouver directement l'élément à l'origine du push.

**Correction recommandée :** transmettre un événement de navigation contenant le message ID (avec une file/identifiant d'événement pour les intents répétés), charger l'inbox protégée par RLS, sélectionner/mettre en évidence l'entrée correspondante si elle est encore accessible, et prévoir un état explicite « notification introuvable » si elle a été supprimée ou si l'utilisateur a changé de compte. Ne jamais afficher le contenu du push non authentifié.

## Risque de collision d'identité Android
`FcmMessagingService.kt` utilise `messageId.hashCode()` à la fois comme requestCode du `PendingIntent` et comme identifiant de notification transmis à `NotificationManager.notify`. Le hash Java est un entier 32 bits avec collisions possibles pour deux chaînes distinctes. En cas de collision, Android peut remplacer une notification existante ou réutiliser son PendingIntent avec les extras mis à jour ; deux annonces différentes peuvent alors ne pas rester indépendantes dans le tiroir de notifications.

**Correction recommandée :** attribuer un identifiant numérique unique à chaque notification avec une stratégie de collision contrôlée et utiliser un requestCode distinct/unique pour le PendingIntent. Conserver la correspondance avec le message ID pour résoudre la navigation après ouverture. Ajouter des tests de collision déterministes.

## Contrôles déjà présents
- Le push reste volontairement sans contenu ; le texte est récupéré depuis l'inbox protégée.
- L'affichage est conditionné par la permission, l'identité du destinataire et la présence d'un message ID.
- Les tests actuels vérifient le déclencheur explicite et les libellés de secours, mais ne vérifient ni la conservation du message ID jusqu'à la destination, ni l'unicité des identifiants Android.
- L'accès aux notifications de l'alliance est déjà soumis aux protections serveur/RLS auditées précédemment ; aucune modification de politique n'a été effectuée dans ce lot.

## Résultat
- Un défaut de navigation confirmé : l'ID est validé puis abandonné, seule l'ouverture de l'onglet Alliance est demandée.
- Un risque de collision confirmé dans l'usage de `String.hashCode()` comme identité de notification et de PendingIntent.
- Aucun patch appliqué : la correction doit être conçue de bout en bout entre FCM, Activity, état Compose et chargement de l'inbox, avec une stratégie d'identifiants stables.
- Aucun test, lint, build, compilation APK ou workflow GitHub Actions exécuté, conformément à la consigne de différer la campagne globale.
- Aucune écriture Supabase ou donnée de production modifiée.
- Dépôt contrôlé : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main` uniquement. Le dépôt GitHub 1 n'a pas été modifié.
