# Android — audit de l’interface lors du changement de profil

## Lot — états temporaires des calculateurs de ressources

### Constat
Le changement de profil dans `LandsOfJailApp.kt` remplace correctement les données métier du joueur et réinitialise le résultat de conseil. En revanche, plusieurs contrôles temporaires de `ResourcesScreenExtracted` utilisaient `remember` sans clé de profil. Compose pouvait donc conserver visuellement les sélections ou saisies du joueur précédent : type de troupe Forticlad, niveau cible, bornes étoiles/tomes et champs du formulaire d’événement.

### Correction
Les 12 états temporaires des calculateurs et du formulaire d’événement sont désormais mémorisés avec `remember(profileId)`. Le sous-onglet était déjà lié au profil.

### Décision sur les routines
Les minuteurs de routine hors-jeu restent volontairement app-wide : ils représentent des rappels de l’appareil, pas la progression d’un joueur. Ils ne sont donc pas réinitialisés lors du changement de profil. Leur stockage et leur migration historiques sont conservés.

### Test ajouté
`ProfileScopedDataIsolationTest` vérifie les 12 clés de profil et confirme que les routines restent partagées.

### Limites
- Tests non exécutés.
- Aucun build Android, aperçu PNG, workflow ou APK lancé.
- Audit ciblé sur l’écran Ressources ; il ne certifie pas tous les états temporaires des autres écrans.

## Complément — Coach tactique, héros et robots

### Correction
Les quatre paramètres temporaires du Coach tactique sont maintenant indexés sur `activeProfileId` : mode d'événement, position, capacité de marche et gorille sélectionné. Un changement de profil repart ainsi sur les valeurs neutres du Coach au lieu de reprendre les choix du joueur précédent.

### Vérifications statiques
- Le changement de joueur revient au tableau de bord et efface le résultat de conseil courant.
- Les réponses tardives du Coach sont comparées à leur contexte complet, dont l'identifiant du profil et les données de héros/robots/puissance ; une réponse d'un ancien profil n'est pas affichée.
- Les détails asynchrones d'un héros sont acceptés uniquement si la requête correspond toujours au héros sélectionné.
- Les écrans Héros, Robots et Conseils sont quittés lors du changement de profil (retour au tableau de bord) ; leurs états de formulaire locaux ne restent donc pas montés entre deux profils.

### Tests ajoutés
- Paramètres du Coach tactique liés au profil.
- Retour au tableau de bord et garde contre les réponses tardives.
- Protection des détails asynchrones du héros.

### Limites
Tests toujours non exécutés ; pas de build, workflow, aperçu PNG ni APK.
