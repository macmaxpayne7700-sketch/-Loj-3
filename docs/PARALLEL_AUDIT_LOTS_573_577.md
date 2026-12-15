# Lots 573 à 577 — identité de compte pendant la lecture cloud

Branche : `android/rebuild-from-main`  
Base vérifiée avant intervention : `96272fc3ffced995daa86be7ff7a2fba34d09a0e`

## Lot 573 — lecture multi-profils : contrôle d'identité après la réponse HTTP

**FAIT — correction intégrée**

`fetchGameAccountProfiles(expectedUserId)` vérifiait déjà l'identité après le renouvellement de session et avant la requête REST. Il manquait un contrôle après réception du corps HTTP : une déconnexion ou un changement de compte pendant le GET pouvait laisser la réponse arriver après le changement local.

La méthode vérifie maintenant, après lecture du corps et avant le décodage/remise des profils, que la session locale correspond toujours au compte qui a lancé la requête. En cas de changement ou de session absente, la liste est rejetée et n'est pas transmise à l'interface.

Commit code : `5a5a7a2862345ea5af2da1daf19d68b0383100c2`.

## Lot 574 — envoi multi-profils

**AUDITÉ — protections existantes confirmées**

- Le lot d'envoi capture une identité de compte unique.
- Chaque profil est envoyé avec `expectedUserId` obligatoire.
- La liste de confirmation est relue avec la même identité.
- Les identifiants stables servent à mettre à jour les profils existants ; aucune suppression des profils cloud n'est déclenchée.
- L'instantané local n'est pas réécrit depuis une ancienne copie Compose pendant l'envoi.

## Lot 575 — attribution et restauration d'un profil cloud

**AUDITÉ — protections existantes confirmées**

- La lecture cloud attribue chaque ligne à l'identifiant du compte authentifié qui a effectué la requête.
- La restauration individuelle vérifie la cohérence entre le propriétaire cloud et la session avant adoption.
- L'adoption d'un ancien profil local reste soumise à une sauvegarde vérifiée et à une confirmation explicite.
- Le changement d'identité détecté au lot 573 empêche désormais de remettre une réponse tardive de liste au flux d'interface.

## Lot 576 — sauvegarde ZIP complète et données locales

**AUDITÉ — protections existantes confirmées**

- L'archive ZIP reste distincte de la synchronisation légère des profils cloud.
- La synchronisation légère retire les URI d'images locales ; la sauvegarde ZIP reste le chemin de transfert complet.
- L'envoi ZIP utilise son propre état TUS chiffré et lié au compte ; aucune modification de l'archive, du stockage distant ou des données du joueur n'a été effectuée dans cette série.

## Lot 577 — validation et limites restantes

**À FAIRE — non validé sur appareil**

- Exécuter les tests unitaires/instrumentés au moment de la campagne finale.
- Tester sur deux appareils la déconnexion ou le changement de compte pendant le GET, puis vérifier qu'aucune liste ou restauration n'est appliquée sous le mauvais compte.
- Valider le transfert téléphone → tablette avec une archive réelle, ses profils multiples, progression Coach et captures référencées.
- Les contrôles de code ne remplacent pas cette validation réelle.

## Exécution et sécurité

- Tests, lint, build, GitHub Actions et APK : **non lancés**.
- Quota Actions et lots K/N : **réservés**.
- Aucune migration Supabase distante, donnée joueur, capture, archive cloud, clé ou secret modifié.
- `main` non modifiée ; branche de travail uniquement.
