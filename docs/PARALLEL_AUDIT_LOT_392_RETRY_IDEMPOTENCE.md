# Lot 392 — reprise des erreurs et idempotence de la validation

Date : 2026-12-14  
Branche : `android/rebuild-from-main`

## Audit

Parcours examiné : traitement de la file, revue humaine, validation du profil, commit du statut de file, bouton de réessai, éléments ignorés et nettoyage de la file.

### Défaut concret corrigé

La validation d’une capture enregistre d’abord le profil (analyses et données extraites), puis le worker marque l’élément de file comme `done`. Si le commit du profil réussissait mais que le commit suivant de la file échouait, l’élément persisté pouvait rester `analyzing`. Au prochain démarrage, il est remis en `waiting` et retraité.

Avant la correction, chaque nouvelle revue générait un nouvel identifiant d’analyse. `mergeNewAnalysis` remplace une analyse uniquement par identifiant : une reprise après ce scénario pouvait donc ajouter une deuxième entrée d’historique pour la même capture.

Correction dans `LandsOfJailApp.kt` : l’identifiant d’analyse validée est désormais dérivé de l’identifiant durable de l’élément de file (`capture-<queueItemId>`). Si le même élément est retraité, `prependOrReplaceById` remplace son entrée précédente au lieu de dupliquer l’historique.

## Autres comportements confirmés

- Les erreurs sont conservées dans la file avec un résumé et peuvent être réessayées explicitement.
- Le bouton de réessai remet uniquement les éléments `error` en `waiting` et efface leur ancien résumé.
- Les éléments `skipped` restent distincts des éléments validés ; ils ne sont pas automatiquement réessayés.
- La confirmation n’est déclarée terminée qu’après le commit durable du profil.
- Si ce commit échoue, l’analyse reste dans la file et le message indique qu’elle peut être réessayée.
- Après redémarrage, un statut `analyzing` revient à `waiting`, ce qui assure la reprise ; l’identifiant stable rend maintenant cette reprise idempotente dans l’historique.
- Le nettoyage de la file ne s’affiche que lorsqu’il n’y a plus d’éléments en attente ni en erreur.

## Validation restant à faire

Le correctif n’a pas été compilé ni testé dans cette étape. Le groupe K devra simuler l’échec du commit du statut après validation du profil, redémarrer l’application et vérifier qu’une seule analyse existe pour la capture. Il faudra aussi tester le réessai après erreur réseau, l’ignorance volontaire et l’échec du commit profil.

## Impact

- Code modifié : identifiant stable de l’analyse au moment de la validation.
- Aucun test, lint, build Gradle, workflow Actions ou APK lancé.
- Aucune donnée utilisateur modifiée.
- Aucune modification Supabase.
- `main` non touchée.
