# Lots 6793–6872 — cycle de vie des comptes, notifications et jetons push

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`  
Type : audit ciblé, sans migration ni modification de production.

## Périmètre inspecté

- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/SupabaseAccountCard.kt`
- `supabase/migrations/20261204090600_secure_officer_messages_and_member_inbox.sql`
- `supabase/migrations/20261208110000_alliance_push_tokens.sql`
- `supabase/functions/send-alliance-push/index.ts`
- `src/components/AccountAccess.tsx`

## Défauts et risques confirmés

### 1. Suppression d’un compte Auth bloquée par les notifications dont il est l’auteur — priorité élevée

La table `alliance_member_notifications` déclare `author_user_id uuid not null references auth.users(id) on delete restrict`. Les notifications destinataires sont supprimées en cascade quand le compte destinataire est supprimé, mais les lignes dont le compte supprimé est l’auteur empêchent la suppression de cette identité Auth tant qu’elles existent.

Le code de l’application présente l’inscription, la connexion et la déconnexion, mais aucun parcours de suppression de compte. Le schéma confirme donc également qu’une suppression administrative ou future procédure de suppression RGPD peut échouer pour un utilisateur ayant publié des annonces distribuées dans l’inbox.

**Correction à concevoir :** définir explicitement la politique de conservation des notifications (anonymisation de l’auteur, suppression contrôlée ou table d’auteurs dépersonnalisée), puis migrer les références et ajouter un test de suppression d’un auteur ayant des notifications. Ne pas remplacer aveuglément `RESTRICT` par `CASCADE`, car cela effacerait l’historique des destinataires.

### 2. Désinscription FCM au logout non garantie hors réseau — priorité moyenne

`signOut()` tente `unregisterFcmTokenForSession()`, puis ignore volontairement l’échec réseau et poursuit la révocation distante et l’effacement local. Le commentaire explique que la déconnexion locale doit rester possible en cas de panne. Si la suppression REST du jeton échoue, la ligne `alliance_push_tokens` demeure liée à l’ancien compte. Le mécanisme de réinscription utilise une clé unique `(user_id, device_id)`, donc une connexion ultérieure sous un autre compte crée une autre ligne sans nettoyer automatiquement l’ancienne.

La fonction push envoie les notifications aux membres encore actifs de l’alliance et utilise les jetons enregistrés. Le contenu de l’annonce n’est pas placé dans le push, ce qui limite l’exposition, mais l’ancien compte peut continuer à déclencher des notifications sur un appareil qui vient d’être déconnecté.

**Correction à concevoir :** conserver une demande locale de désinscription à rejouer lors d’une prochaine session autorisée, ou concevoir une révocation serveur fiable. Garder la déconnexion locale non bloquante, mais rendre l’échec visible et traçable. Ajouter un test réseau hors ligne puis reconnexion sous un autre compte.

## Contrôles positifs

- Les jetons FCM sont isolés par utilisateur via RLS et la clé unique inclut l’installation.
- La suppression d’un compte destinataire cascade ses lignes de notifications et ses jetons FCM.
- Le logout sérialise l’inscription/désinscription FCM avec un mutex et l’actualisation de session.
- La fonction push authentifie le JWT, vérifie que l’annonce appartient à l’émetteur, vérifie le rang R4/R5 et filtre les destinataires encore membres actifs.
- Le payload FCM ne contient pas le texte de l’annonce ; l’inbox protégée reste la source autoritative.
- Le composant d’accès web n’expose que connexion et inscription, pas d’action de suppression de compte.

## Décision de ce lot

Aucun patch ni migration appliqué. Les deux problèmes nécessitent une décision de politique de conservation et un parcours de reprise fiable ; un changement isolé de contrainte ou un blocage de logout risquerait de supprimer des données utiles ou d’empêcher une déconnexion.

## Validation

- Lecture des fichiers et des définitions SQL uniquement.
- Aucun test, lint, build, compilation, APK ou workflow GitHub Actions exécuté, conformément à la consigne d’attendre la fin de tous les lots.
- Aucune requête d’écriture Supabase, aucune modification de données ou de configuration de production.
- Aucun changement dans le dépôt GitHub 1.
