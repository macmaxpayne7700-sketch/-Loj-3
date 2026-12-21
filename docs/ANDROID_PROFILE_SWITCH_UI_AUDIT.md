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
