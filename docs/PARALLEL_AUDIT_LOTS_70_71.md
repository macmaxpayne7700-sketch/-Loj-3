# Lots 70–71 — notifications Alliance et disponibilité Edge (14/12/2026)

Branche : `android/rebuild-from-main`
Projet Supabase : `cegtwxvidiiqgyfqzdix`
Contrôles SQL réels effectués sur le schéma distant. Aucun test utilisateur, build, Actions, APK ou déploiement Edge lancé.

## Lot 70 — marquer une notification comme lue (P5.5/P5.7)
**FAIT — CORRIGÉ ET VÉRIFIÉ SUR SUPABASE.**
- Le client Android appelle `PATCH /rest/v1/alliance_member_notifications?id=eq.<uuid>` avec uniquement `read_at`.
- Avant correction, la table avait une politique RLS SELECT et une politique RLS UPDATE qui limitaient le destinataire à un membre actif de l'alliance, mais le rôle `authenticated` ne possédait aucun privilège SQL UPDATE. La politique seule ne suffisait donc pas à autoriser l'opération.
- Correctif minimal appliqué : `GRANT UPDATE (read_at) ON public.alliance_member_notifications TO authenticated`. Aucun droit UPDATE global sur la table n'a été accordé.
- Migration versionnée ajoutée au dépôt : `supabase/migrations/20261214094700_grant_notification_read_at_update.sql`.
- Vérification distante après application : `has_column_privilege(..., 'read_at', 'UPDATE') = true`, `has_table_privilege(..., 'UPDATE') = false`, une politique UPDATE et une politique SELECT présentes.
- Les conditions RLS restent inchangées ; les utilisateurs ne reçoivent pas le droit de modifier le titre, le corps, l'auteur, le destinataire ou l'alliance.
- **À TESTER au lot K :** vrai PATCH avec compte membre actif, compte non membre, autre destinataire et tentative de modifier une colonne autre que `read_at`. La vérification effectuée ici porte sur les privilèges et politiques, pas sur une session utilisateur réelle.

## Lot 71 — Edge Function push Alliance (P5.5)
**BLOQUÉ — ABSENCE DE FONCTION DÉPLOYÉE CONFIRMÉE.**
- Le code Android appelle `/functions/v1/send-alliance-push`.
- Le code source existe dans `supabase/functions/send-alliance-push/index.ts`, mais l'inventaire réel Supabase `list_edge_functions` retourne une liste vide : aucune Edge Function n'est actuellement déployée dans ce projet.
- Le code de la fonction dépend aussi de `FIREBASE_SERVICE_ACCOUNT_JSON`. La présence/validité de ce secret n'a pas été vérifiée et aucun secret n'a été lu ou modifié.
- **À FAIRE :** déployer explicitement `send-alliance-push`, configurer le secret Firebase côté Supabase, vérifier les secrets Supabase système, puis tester annonce R4/R5, membre actif, membre sorti, jeton invalide et erreurs FCM. Ne pas déployer tant que la configuration Firebase n'est pas confirmée.
- Aucun déploiement ni modification de secret dans ce lot.

## Bilan
- **FAIT :** privilège SQL minimal corrigé et vérifié ; migration locale versionnée.
- **BLOQUÉ / À FAIRE :** déploiement de la fonction push et configuration du secret Firebase.
- **NON EXÉCUTÉ :** test REST avec comptes réels, tests RLS automatisés, build, Actions, APK, déploiement Edge.
- **NON MODIFIÉ :** données joueurs, comptes, sauvegardes, jetons FCM et secrets.
- Lots K (tests finaux) et N (APK final) restent réservés.
