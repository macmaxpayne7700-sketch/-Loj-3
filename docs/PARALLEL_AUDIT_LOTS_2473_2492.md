# Groupe de lots 2473–2492 — rôles de la Cage

Branche : `android/rebuild-from-main`

## Objectif

Éviter de générer une recommandation de Trial Cage avec le rôle « solo » ou une position hors des deux scénarios prévus par la spécification : chef de rally et participant.

## Modifications

- `AdviceScreen.kt` : ajout de `isTrialCagePositionSupported`, qui n'accepte que `leader` et `joiner`.
- Le choix « Solo » n'est plus proposé lorsque le mode Trial Cage est sélectionné.
- Le bouton de génération des conseils est désactivé pour la Cage si la position mémorisée n'est ni `leader` ni `joiner`. Cela empêche de lancer le calcul avec une position obsolète provenant d'un autre mode.
- Les autres événements conservent leur choix « Solo ».

## Tests ajoutés

Dans `AdviceDamageAverageTest.kt` :
- Acceptation de `leader` et `joiner`.
- Rejet de `solo`, chaîne vide et rôle `garrison`.

Tests ajoutés mais non exécutés conformément à la consigne de différer la validation globale.

## Limites / suite

Cette modification verrouille le sélecteur et l'action de génération côté interface. Elle ne prétend pas classer les héros ni valider leurs compétences : ces recommandations nécessitent toujours le roster réel, les niveaux/compétences confirmés et la vérification des bonus Rally Bonus en jeu.

Aucun build, test global, lint, workflow Actions ou APK lancé. Aucune donnée utilisateur, profil ou donnée Supabase modifiée. La branche `main` n'a pas été modifiée.
