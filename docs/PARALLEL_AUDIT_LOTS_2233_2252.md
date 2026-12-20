# Groupe 2233–2252 — intégrité du compteur outbox

Date : 16/12/2026  
Branche : android/rebuild-from-main

## Changements
- Ajout de generationCounterCorruptionFailsClosedWithoutReplacingPendingSnapshot : un compteur durable corrompu bloque les écritures et préserve le snapshot existant.
- Ajout de exhaustedGenerationCounterDoesNotWrapOrReuseAnOlderGeneration : Long.MAX_VALUE ne peut pas provoquer de retour à zéro ou de réutilisation.

## Décisions de sécurité
- Le producteur Compose et le Worker ne sont toujours pas raccordés ensemble à l'outbox.
- Aucun changement de production n'est effectué dans ce groupe.
- Ne pas activer le Worker pour le profil actif avant le retrait coordonné du writer Compose.

## Validation
- Tests ajoutés mais non exécutés.
- Aucun build, lint, workflow Actions ou APK lancé.
- Aucune donnée utilisateur, sauvegarde, session, compte ou donnée Supabase modifiée/supprimée.
- main inchangée.

## Prochaine étape
Préparer le contrat de transfert unique producteur → outbox → Worker, puis un test de concurrence multi-processus avant activation.
