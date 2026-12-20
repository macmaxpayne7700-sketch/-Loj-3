# Lots 300 à 304 — garde d’identité des actions Alliance

Branche : `android/rebuild-from-main`
Fichier modifié : `android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt`
Commits code : `005e04fcd2d387ae3ebe55885771bcdd8f7625dc`, puis `a2ac2da269ec691cfb42815aff63bb497fdef69f`.

## Résultat par lot

| Lot | Contrôle | Statut |
|---|---|---|
| 300 | Identité courante du compte et de l’alliance exposée via `rememberUpdatedState`; contrôle du compte de session avant publication. | CODE FAIT — non testé |
| 301 | Synchronisation du profil : résultat ignoré si le compte/lien a changé pendant l’appel ; actualisation du roster revérifiée après l’appel. | CODE FAIT — non testé |
| 302 | Actualisation cloud manuelle : vérification après rang, roster, annonces, demandes, vérifications et notifications avant mise à jour de l’interface. | CODE FAIT — non testé |
| 303 | Publication d’annonce : vérification après le POST ; lecture des annonces revérifiée avant publication du résultat dans l’interface. | CODE FAIT — non testé |
| 304 | Autres actions manuelles (création/acceptation d’invitation, demandes, changement de rang, transfert R5, épinglage, validation de profil, lecture/suppression de notification ou annonce) encore à examiner et protéger individuellement. | À FAIRE |

## Limites importantes

- Cette série ne prétend pas sécuriser toutes les coroutines Alliance.
- Les contrôles empêchent l’interface de publier certains résultats tardifs ; ils n’annulent pas une opération serveur déjà envoyée.
- La publication d’annonce peut déjà avoir réussi côté serveur avant un changement d’identité ; la garde empêche seulement de rattacher son résultat à la nouvelle interface.
- Il faut encore couvrir les actions listées au lot 304 et ajouter des tests déterministes de changement A→B, compte X→Y et réponse tardive.
- Aucune migration Supabase, donnée distante, adhésion, notification ou jeton FCM n’a été modifié.

## Validation

- Lecture du fichier après les deux commits et vérification du HEAD de branche.
- Aucun test, build Android, APK ou workflow GitHub Actions exécuté.
- `main` et les branches historiques non modifiés.
- Lots K et N réservés à la validation finale.

## Suite

Poursuivre les actions manuelles restantes sans élargir les modifications serveur. Ajouter les tests de concurrence avant de déclarer l’Alliance stabilisée.
