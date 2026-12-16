# Groupe de lots 2553–2572 — identité des requêtes d’alliance

## Périmètre
Revue du garde-fou qui empêche une réponse asynchrone d'une ancienne requête d'alliance d'être appliquée après un changement de compte ou d'alliance.

## Correction réalisée
Dans `AllianceRequestIdentity.kt`, l'acceptation d'une réponse exige désormais que l'identifiant d'alliance attendu soit non vide, en plus de l'identifiant utilisateur attendu. Les deux identités doivent toujours correspondre exactement à celles du contexte courant.

Cela ferme le cas limite où une requête démarrée sans alliance (identifiant vide ou composé d'espaces) pouvait être considérée comme encore actuelle si le contexte courant portait la même valeur vide.

## Tests ajoutés
`AllianceRequestIdentityTest.kt` vérifie explicitement le rejet d'un identifiant d'alliance vide et composé d'espaces. Les tests sont ajoutés mais **non exécutés** dans l'attente de la phase de validation finale.

## Vérifications et limites
- Aucun build, test, lint, workflow GitHub Actions ou APK lancé.
- Aucune donnée de compte, d'alliance ou de membre modifiée.
- Cette protection concerne la validation locale des réponses asynchrones ; elle ne remplace pas les contrôles d'autorisation côté serveur.
