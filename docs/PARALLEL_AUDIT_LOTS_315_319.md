# Lots 315 à 319 — actions sensibles Alliance protégées

Branche : android/rebuild-from-main
Fichier : android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt
Commit code : a45674566efe969ee3b41a07200ca7a6e1ad8918

| Lot | Action | Résultat |
|---|---|---|
| 315 | Changement de rang d'un membre | Identité compte/alliance capturée avant mutation ; retour ignoré si le contexte a changé ; roster rechargé seulement si le contexte reste valide. |
| 316 | Transfert R5 | Mutation et relectures du rang/roster contrôlées avant mise à jour UI. |
| 317 | Vérification du profil membre | Résultat et relecture des vérifications protégés contre un changement de compte/alliance. |
| 318 | Contrôle des effets secondaires UI | Les états actionStatus, cloudRank, permissions, cloudMembers et profileVerifications ne sont publiés qu'après validation du contexte dans les chemins modifiés. |
| 319 | Risque résiduel | Les mutations déjà envoyées au serveur ne sont pas annulées ; invitations, décisions de demandes, épinglage, lecture/suppression de notifications et annonces restent à protéger. Tests de concurrence non exécutés. |

## Important

Ces protections évitent qu'une réponse d'une ancienne alliance ou d'un ancien compte remplisse l'interface actuelle. Elles ne constituent pas une transaction d'annulation côté serveur. Un transfert R5 ou un changement de rang peut être validé côté serveur avant que l'application constate que le contexte UI a changé.

Aucun test/build/Actions/APK exécuté. Aucune migration ou mutation Supabase distante, aucune donnée joueur modifiée. main et branches historiques intacts. Lots K et N réservés.
