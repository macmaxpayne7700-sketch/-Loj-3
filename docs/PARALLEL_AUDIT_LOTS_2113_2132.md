# Groupe 2113–2132 — acquittement durable de l'outbox

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Modifications de code
- Ajout d'un journal atomique `.acknowledged`, séparé du compteur de génération.
- Nouvelle méthode `acknowledgeIfGeneration()` : vérifie la génération en attente, persiste l'acquittement avant la suppression du payload.
- À la lecture, une génération déjà acquittée est ignorée et son ancien fichier est nettoyé. Cela ferme la fenêtre de rejeu si le processus s'arrête après le commit de l'acquittement.
- `write()` et `writeNext()` refusent la réutilisation d'une génération déjà acquittée.
- `clearIfGeneration()` reste compatible et devient un alias d'acquittement durable.
- Test ajouté : acquittement conservé après recréation du store, ancienne génération refusée, génération suivante correctement allouée.

## Lots parallèles
- 2113–2116 : journal d'acquittement atomique.
- 2117–2120 : nettoyage après redémarrage et non-rejeu.
- 2121–2124 : monotonie et refus des anciennes générations.
- 2125–2128 : compatibilité de l'API de suppression conditionnelle.
- 2129–2132 : tests de persistance et limites documentées.

## Limites / sécurité
- L'outbox n'est pas encore raccordée à Compose ni consommée par WorkManager.
- Aucun envoi réseau n'a été déplacé ; pas de double écrivain introduit.
- Le test de panne précis entre l'écriture du journal et le nettoyage physique reste à compléter par injection de panne.
- Aucun profil, compte, session ou donnée Supabase modifié.
- Tests non exécutés ; aucun build, lint, Actions ou APK.
- `main` non modifiée.
