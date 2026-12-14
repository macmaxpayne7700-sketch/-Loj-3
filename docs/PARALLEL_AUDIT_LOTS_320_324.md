# Lots 320 à 324 — actions Alliance restantes protégées

Branche : android/rebuild-from-main
Fichier : android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt
Commits code :
- bb5eeac17ecb181d9bdb6e968d4a98fc57804380
- 2be7fbe0b75e1148c3e9a29b4484eb0ddffc990f
- 7c93770b72255a1f5647b077833ad30c9bf711bb
- 325bf6b5f938e817ca00256f0ff30f686ec4b213

| Lot | Action | Résultat |
|---|---|---|
| 320 | Création d'alliance, acceptation d'invitation et génération de code | Identité compte/alliance vérifiée après chaque appel avant de relier l'alliance ou d'afficher le code. |
| 321 | Soumission et annulation de demande d'adhésion | Résultat et relecture des demandes protégés contre changement de compte/alliance. |
| 322 | Acceptation/refus des demandes et épinglage d'annonce | Mutation et effets UI contrôlés ; relectures du roster et des vérifications limitées au contexte initial. |
| 323 | Lecture d'une notification et suppression d'une annonce | Résultat non publié si le compte ou l'alliance a changé pendant l'appel. |
| 324 | Envoi push après publication | Le push est déclenché uniquement si le contexte est encore valide ; son retour est vérifié avant d'actualiser l'état UI. |

## Limites / validations restantes

- Les contrôles protègent l'interface et évitent de lancer certaines étapes secondaires après un changement de contexte ; ils n'annulent pas une mutation serveur déjà acceptée.
- La création ou acceptation d'une alliance peut être validée à distance juste avant un changement de session ; la vérification évite alors de relier le nouvel identifiant à l'interface du compte suivant, mais il faut un parcours de récupération côté serveur/app pour éviter un résultat orphelin.
- Les tests déterministes compte X→Y, alliance A→B, retour réseau tardif et mutation acceptée juste avant changement de session restent à écrire et exécuter.
- Aucune migration ou mutation Supabase distante, aucune donnée joueur modifiée.
- Aucun test/build/Actions/APK exécuté ; main et branches historiques intactes ; lots K et N réservés.
