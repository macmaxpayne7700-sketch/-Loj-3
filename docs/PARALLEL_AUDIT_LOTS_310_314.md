# Lots 310 à 314 — autres rafraîchissements Alliance protégés

Branche : android/rebuild-from-main
Fichier : android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt
Commit code : c12dcca816e4bb1c8c3ec61b604ca557f0ce9758

| Lot | Action | Résultat |
|---|---|---|
| 310 | Récupération des adhésions cloud du compte | Capture de l'identité compte/alliance avant l'appel ; résultat ignoré si le contexte a changé. |
| 311 | Récupération des demandes personnelles | Même contrôle après l'appel, avant publication dans l'état Compose. |
| 312 | Actualisation manuelle des demandes d'adhésion de l'alliance | Identité capturée ; succès/erreur affichés uniquement si l'alliance et le compte sont toujours les mêmes. |
| 313 | État d'occupation de l'interface | Le bouton de rafraîchissement libère cloudBusy même si le résultat est devenu périmé. |
| 314 | Vérification du périmètre restant | Les actions de mutation (invitation, acceptation/refus, rang, R5, épinglage, validation de profil, lecture/suppression) restent à protéger et tester. |

## Limites

- Ces gardes empêchent la mise à jour de l'interface par une réponse tardive ; elles n'annulent pas une opération déjà envoyée au serveur.
- Les autres actions de mutation ne sont pas déclarées sécurisées par cette série.
- Les tests déterministes compte X→Y, alliance A→B et réponse tardive restent à écrire/exécuter.
- Aucun test/build/Actions/APK exécuté ; aucun accès en écriture à Supabase et aucune donnée distante modifiée.
- main et les branches historiques restent intacts ; lots K et N réservés à la validation finale.
