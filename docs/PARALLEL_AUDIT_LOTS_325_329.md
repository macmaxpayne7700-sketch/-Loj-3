# Lots 325 à 329 — tests déterministes d'identité Alliance

Branche : android/rebuild-from-main

Fichiers :
- android/app/src/main/java/com/landsofjail/assistant/ui/AllianceRequestIdentity.kt
- android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt
- android/app/src/test/java/com/landsofjail/assistant/ui/AllianceRequestIdentityTest.kt

Commits :
- d539717d7082be3329589de81344cc14b23d8184 — extraction du prédicat pur ;
- 3dc29c384defb86b4ef7dc8b488602784fa416ff — branchement dans l'écran ;
- 6fb8d8f224b22d993da9b42c91fbb73dd93c109e — quatre tests unitaires.

| Lot | Vérification | Statut |
|---|---|---|
| 325 | Prédicat identité compte + alliance isolé dans une fonction pure | CODE FAIT |
| 326 | Même compte et même alliance : réponse autorisée | TEST AJOUTÉ — non exécuté |
| 327 | Changement d'alliance A→B : réponse refusée | TEST AJOUTÉ — non exécuté |
| 328 | Changement de compte X→Y : réponse refusée | TEST AJOUTÉ — non exécuté |
| 329 | Identité sans utilisateur authentifié : réponse refusée | TEST AJOUTÉ — non exécuté |

Le contrôle Compose vérifie toujours également l'identité de session réelle et la dernière identité observée par la composition. Les tests isolent le prédicat ; ils ne remplacent pas encore les tests de coroutine avec réponses réseau différées ni les tests d'intégration Supabase/RLS.

Aucun test/build/Actions/APK exécuté. Aucune migration ou mutation Supabase distante, aucune donnée joueur modifiée. main et branches historiques intacts ; lots K et N réservés.
