# Lots 7113–7192 — autorisations Supabase et distribution des notifications push

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`  
Type : audit statique des migrations SQL et de l'Edge Function push. Aucune opération sur le projet Supabase distant.

## Périmètre inspecté

- `supabase/migrations/20261208110000_alliance_push_tokens.sql`
- `supabase/functions/send-alliance-push/index.ts`
- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt` (inscription et suppression des tokens)
- `android/app/src/main/java/com/landsofjail/assistant/service/FcmMessagingService.kt`
- Migrations d'accès aux pièces jointes privées, annonces d'alliance et notifications, RPC de retrait de candidature.

## Défauts / risques confirmés

### 1. Nombre de tokens push non plafonné par compte

La table `alliance_push_tokens` impose une unicité sur `(user_id, device_id)`, mais ne limite pas le nombre de `device_id` par utilisateur. La policy RLS autorise chaque utilisateur authentifié à insérer autant de lignes que ses propres identifiants ; elle ne vérifie ni plafond, ni format UUID de `device_id`. Le client Android utilise normalement un UUID persistant, mais ce contrôle client n'est pas une garantie serveur.

Conséquence : un compte peut créer un grand nombre de lignes de routage push sous des identifiants distincts. La fonction de diffusion récupère toutes les inscriptions des membres ciblés et les traite sans pagination ni plafond global. Cela permet d'augmenter artificiellement le travail de la fonction et le nombre d'envois FCM.

### 2. Un même token FCM peut être enregistré plusieurs fois

La contrainte d'unicité ne porte pas sur `fcm_token`. Un même jeton peut donc être inscrit sous plusieurs identifiants d'installation pour un même utilisateur. La fonction push parcourt chaque ligne, sans déduplication des valeurs `fcm_token`, et peut envoyer plusieurs fois la même annonce au même terminal.

Le client Android évite normalement ce cas en réutilisant son identifiant d'installation, mais la base accepte d'autres combinaisons par accès direct autorisé.

### 3. Fan-out FCM sans limite de concurrence ni délai explicite

La fonction exécute `Promise.all(registrations.map(...))`. La quantité de requêtes simultanées dépend donc directement du nombre de lignes enregistrées. Les appels à Google FCM ne comportent pas de signal d'annulation/délai explicite dans le code examiné. Une réponse lente peut retarder l'ensemble de la diffusion, et un grand nombre d'inscriptions multiplie les appels concurrents.

## Contrôles positifs

- RLS activée sur les tokens et policies owner-only pour lecture, insertion, mise à jour et suppression.
- Le client Android lie le `user_id` au compte de session et vérifie localement la forme UUID du `device_id`.
- L'Edge Function valide le JWT avec `auth.getUser`, vérifie l'auteur de l'annonce et exige un rang R4/R5 actif.
- Les destinataires sont recoupés avec les membres encore actifs avant l'envoi.
- Le contenu de l'annonce n'est pas placé dans le payload FCM ; l'inbox protégée reste la source de vérité.
- Un token n'est supprimé que si FCM retourne explicitement `UNREGISTERED`.
- La fonction refuse les méthodes autres que POST, vérifie le format de l'identifiant d'annonce et ne révèle pas les détails internes en cas d'erreur.

## Recommandations de correction

1. Déplacer l'inscription des tokens derrière une RPC serveur atomique : valider l'identifiant d'installation, appliquer un plafond par utilisateur et définir explicitement la rotation / réaffectation d'un token.
2. Garantir l'unicité du token FCM selon une politique métier claire (au minimum par utilisateur ; éventuellement globalement si la réaffectation entre comptes est gérée).
3. Dédupliquer les tokens avant l'envoi, paginer les inscriptions et traiter les envois par lots avec une concurrence bornée.
4. Ajouter un délai d'attente par requête FCM et distinguer les erreurs temporaires des tokens invalides.

Aucun changement SQL n'est appliqué dans ce lot. La migration history Supabase a déjà présenté un écart entre le dépôt et l'historique distant lors des audits antérieurs ; une nouvelle migration doit attendre la réconciliation de cette base et la conception de la politique de rotation des tokens. Ne pas ajouter simplement un index unique sans traiter les doublons existants et la réaffectation entre comptes.

## Autres migrations vérifiées

- Pièces jointes privées des propositions : bucket privé, limites MIME/taille, chemins rattachés au propriétaire et à la proposition, RPC vérifiant l'objet avant association ; trigger de nettoyage à la suppression de la proposition.
- Inbox d'alliance : RLS destinataire, mise à jour limitée à `read_at`, publication réservée aux R4/R5 et fan-out calculé côté serveur.
- Retrait d'une demande d'adhésion : contrôle de propriétaire, verrouillage de ligne et suppression limitée au statut pending.
- Sauvegardes ZIP : bucket privé, chemin de stockage préfixé par l'identifiant Auth, pas de permission UPDATE accordée.

## Validation

- Lecture statique du dépôt uniquement ; aucun accès en écriture au projet Supabase.
- Aucun test, lint, build, compilation, APK ou workflow GitHub Actions exécuté, conformément à la consigne d'attendre la fin de tous les lots.
- Aucun changement de production ou de données.
- Aucun changement dans le dépôt GitHub 1.
