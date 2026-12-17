# Audit parallèle — lots 4653–4672
Date : 2026-12-17
Branche : `android/rebuild-from-main`
Périmètre : confidentialité des messages et notifications d'alliance, inscriptions FCM, Edge Function de diffusion, accès Android et conservation après suppression.

## Résultat
Audit en lecture seule. Aucun code, SQL, migration, donnée ou paramètre de production modifié. Pas de fuite inter-alliance démontrée dans les chemins examinés. Les contrôles RLS des notifications et des jetons FCM sont cohérents avec le modèle attendu.

## 1. Messages d'alliance
- RLS de `alliance_messages` activée.
- Lecture réservée aux R4/R5 de l'alliance et aux développeurs applicatifs.
- Aucun privilège direct INSERT/UPDATE/DELETE n'est accordé à authenticated sur la table dans les grants observés ; les créations, épinglages et suppressions passent par les RPC.
- `post_alliance_message` et les deux signatures `post_alliance_announcement` vérifient côté serveur l'appartenance et le rang R4/R5. L'épinglage est réservé au R5 (avec exception développeur).
- `set_alliance_message_pinned` vérifie le rang du membre de l'alliance liée au message.
- `delete_alliance_message` verrouille la ligne du message et réserve la suppression au R5 ou au développeur applicatif.

Le client Android filtre les messages par alliance et demande les colonnes utiles ; RLS demeure la barrière réelle, pas le filtre client.

## 2. Notifications
- RLS de `alliance_member_notifications` activée.
- SELECT et UPDATE limités au destinataire authentifié et à une adhésion encore active à l'alliance correspondante.
- Le grant UPDATE est limité à la colonne `read_at`, et la politique UPDATE contrôle à la fois USING et WITH CHECK.
- Android ne demande que les champs d'affichage de l'inbox et met à jour `read_at` par identifiant ; le serveur limite toujours les lignes modifiables au destinataire.
- Les notifications portent une copie du titre, du corps et du nom de l'auteur. Elles ne dépendent donc pas du maintien du message source pour afficher le contenu.

Aucun accès inter-destinataire ou inter-alliance n'a été démontré avec ces politiques.

## 3. Jetons FCM et Edge Function
- `alliance_push_tokens` : RLS activée, SELECT/INSERT/UPDATE/DELETE limité à `user_id = auth.uid()`. Les grants directs authenticated sont limités aux opérations nécessaires ; anon ne reçoit pas de droits de lecture/écriture.
- Contrainte unique `(user_id, device_id)`, identifiant d'installation borné et jeton FCM borné.
- Le client Android lie le jeton au compte de la session active, puis appelle l'Edge Function avec le bearer de cette session.
- `send-alliance-push` valide la session via `auth.getUser`, vérifie que l'appelant est l'auteur du message, puis vérifie son rang R4/R5 dans l'alliance source.
- La fonction récupère les destinataires depuis les notifications du message, filtre à nouveau les membres actifs de l'alliance, puis leurs appareils FCM.
- Le payload push ne contient ni titre ni corps de l'annonce. Il transporte uniquement l'identité du destinataire, l'identifiant du message et l'écran de destination. Android compare le destinataire à la session actuellement active avant d'afficher la notification.

Le contrôle serveur et la vérification Android réduisent le risque d'afficher une notification destinée à un ancien compte ou à un membre ayant quitté l'alliance. Une course reste intrinsèquement possible entre le dernier contrôle d'appartenance et la livraison FCM, mais le payload est sans contenu et l'inbox reste protégée par RLS.

## 4. Point de conservation après suppression
La contrainte `alliance_member_notifications_source_message_id_fkey` utilise `ON DELETE SET NULL`. Le RPC `delete_alliance_message` supprime uniquement la ligne de `alliance_messages`. Les copies déjà créées dans `alliance_member_notifications` subsistent donc avec leur titre, leur corps, leur auteur et leur date, mais sans référence au message source.

Conséquence :
- un destinataire encore membre peut continuer à voir une annonce supprimée dans son inbox ;
- un ancien membre ne peut plus la lire pendant son absence, car la RLS exige une adhésion active ;
- s'il rejoint à nouveau cette même alliance, ses anciennes notifications peuvent redevenir visibles.

Il s'agit d'une incohérence de cycle de vie/conservation à arbitrer, pas d'une fuite inter-alliance constatée. Décider explicitement si la suppression d'une annonce doit aussi supprimer ses notifications, les marquer comme rétractées, ou préserver un historique. Ne pas modifier sans définir cette règle produit et les attentes de conservation.

## 5. Point de cycle de vie du compte
Les clés étrangères `author_user_id` de `alliance_messages` et `alliance_member_notifications` utilisent `ON DELETE RESTRICT` vers `auth.users`. Cela peut empêcher la suppression d'un compte ayant publié un message ou créé une notification, tant que ces lignes existent. À intégrer à la politique de suppression/anonymisation de compte ; aucun essai de suppression n'a été effectué.

## 6. Conclusion
- Pas de défaut de lecture cross-alliance démontré pour messages, notifications ou jetons FCM.
- Contrôles de rang et d'identité côté serveur présents pour publication et diffusion.
- Push sans contenu sensible ; inbox authentifiée et RLS-protégée.
- Deux sujets à spécifier : rétention des copies de notifications après suppression d'une annonce et comportement des références d'auteur lors de la suppression/anonymisation d'un compte.
- Les écarts d'historique des migrations Supabase précédemment documentés restent à réconcilier avant toute modification SQL en production.
- Aucun test, lint, compilation, build, APK ou GitHub Actions exécuté, conformément à la consigne de différer la campagne globale.
