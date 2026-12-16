# Groupe 2133–2152 — reprise après interruption de l'acquittement

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Modifications
- Test de panne simulée : le journal `.acknowledged` est durable, mais le processus s'arrête avant la suppression du snapshot. Après recréation du store, la génération acquittée doit être masquée et nettoyée ; la génération suivante doit être supérieure.
- Test de corruption du journal d'acquittement : le store échoue de manière fermée et ne remplace pas le payload en attente.
- Les tests sont ajoutés mais non exécutés.

## Lots parallèles
- 2133–2136 : simulation d'interruption entre acquittement et suppression.
- 2137–2140 : reprise et nettoyage idempotent après recréation du store.
- 2141–2144 : vérification de la monotonie de génération après reprise.
- 2145–2148 : corruption du journal d'acquittement et comportement fail-closed.
- 2149–2152 : audit de concurrence et critères de bascule.

## Limites importantes
- L'outbox reste non raccordée à Compose et non consommée par WorkManager.
- `@Synchronized` protège une instance ; il ne fournit pas un verrou global entre plusieurs instances du store. Avant bascule, garantir un producteur/consommateur unique ou ajouter un verrou inter-instance/processus.
- Aucun profil, compte, session ou donnée Supabase modifié.
- Aucun test exécuté, build, lint, Actions ou APK.
- `main` inchangée.
