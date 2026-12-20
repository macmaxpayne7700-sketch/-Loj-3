# Lots 225 à 229 — routines, minuteries et isolation multi-profils

Branche : `android/rebuild-from-main`
HEAD de départ : `016397b14bbf59a5905aa49938a75cfe51882313`
Fichiers contrôlés : `ResourcesScreen.kt`, `CloudPlayerProfileBackupCard.kt`, `PlayerProfileBackupArchive.kt`, `ProgressionPlayerProfile.kt`.
Aucun changement de code ou de données ; aucun test/build/Actions/APK exécuté.

## Lot 225 — stockage local des routines
**ÉTAT : SAUVEGARDE LOCALE PRÉSENTE ; ISOLATION PAR PROFIL NON DÉMONTRÉE.**

Dans `ResourcesScreenExtracted` :
- le chargement appelle `loadAndroidRoutineItems(routineContext)` sans identifiant de profil ;
- l'autosave écrit `ROUTINE_STATE_KEY` dans les SharedPreferences `loj_assistant`, sans identifiant de profil visible dans le contrat de l'écran ;
- le mécanisme utilise `BackupStorageCoordinator`, génération monotone, commit contrôlé et suspend l'autosave après erreur de lecture ;
- le chargement est relancé après `backupRestoreGeneration`, mais pas à partir d'une clé de profil explicite.

**RISQUE :** les minuteries/routines semblent être un état global de l'installation plutôt qu'un état attaché à chaque profil joueur. Un changement de profil peut donc exposer le même jeu de routines/minuteries à plusieurs profils.

**À FAIRE :** tracer les fonctions `loadAndroidRoutineItems` / `encodeRoutineItems` et leurs clés de stockage, puis concevoir une migration vers une clé par profil sans perdre les routines historiques. Ne pas déplacer ni réinitialiser les données existantes avant d'avoir un mapping vérifié.

## Lot 226 — inclusion dans ZIP complet
**ÉTAT : SNAPSHOT GLOBAL INCLUS ; MODÈLE PAR PROFIL À CLARIFIER.**

`PlayerProfileBackupArchive` inclut `routine_items_v1` et les préférences historiques de routines dans un payload ZIP. L'import remplace le snapshot local de routines avec celui de l'archive et sait migrer les anciennes préférences.

Cela permet un transfert complet appareil→appareil, mais ne prouve pas une sauvegarde indépendante des routines de chacun des profils. Le ZIP contient une seule propriété `routineItemsJson`, pas une collection indexée par `profileId`.

**À FAIRE :** définir si les routines sont personnelles au profil joueur ou communes à l'installation. Si personnelles, versionner le format ZIP et inclure une map `profileId → routines`, avec migration rétrocompatible du snapshot global. Si communes, l'indiquer explicitement dans l'interface et tester le comportement lors d'un changement de profil.

## Lot 227 — synchronisation cloud JSON par profil
**ÉTAT : PROFIL + PROGRESSION ; ROUTINES ET IMAGES EXCLUES EXPLICITEMENT.**

`CloudPlayerProfileBackupCard` encode les profils joueur et leur `ProgressionPlayerProfile`, valide le payload et le synchronise un par un via `game_account_profiles`. L'écran indique explicitement que les routines/minuteries et images locales ne font pas partie de cette synchronisation JSON.

Le parcours ZIP privé cloud distinct inclut bien routines et images, mais sous la forme d'une archive complète de l'appareil, non d'une synchronisation indépendante des routines de chaque profil.

**À FAIRE :** documenter les deux garanties séparément et éviter d'afficher « synchronisation complète par profil » lorsque seul le ZIP complet contient routines et images. Définir la politique de fraîcheur et de conflit entre JSON profil et archive ZIP.

## Lot 228 — reprise et sécurité des minuteurs
**ÉTAT : PROTECTIONS PRÉSENTES ; TESTS APPAREIL MANQUANTS.**

Le code :
- refuse de sauvegarder des valeurs par défaut après un échec de lecture ;
- contrôle le résultat du commit ;
- vérifie une génération d'autosave avant écriture ;
- valide les durées, échéances et pauses dans le ZIP ;
- rejette l'état simultané « échéance active » et « pause active », ainsi que les temps restants supérieurs à la durée configurée.

**À VALIDER :** redémarrage en cours de minuteur, horloge système modifiée, passage heure d'été/hiver, changement de profil, import ZIP en cours, pause/reprise et interruption pendant commit. Ne pas supposer que le temps restant est correct sans vérifier la sémantique du timestamp.

## Lot 229 — décision et plan de migration
**ÉTAT : DÉCISION PRODUIT REQUISE AVANT MODIFICATION.**

Question structurante : les routines et minuteurs doivent-ils être :
1. communs à toute l'installation ;
2. indépendants pour chaque profil joueur ;
3. communs par compte cloud mais indépendants des profils de jeu ?

Le comportement actuel observé ressemble à un stockage global local et un snapshot global ZIP. Le cloud JSON des profils ne les synchronise pas ; l'archive ZIP privée les transporte en bloc.

**À FAIRE :** conserver les routines historiques à l'identique, attribuer un profil uniquement après correspondance certaine, prévoir une migration réversible et des tests multi-profils. Aucune valeur historique ne doit être écrasée par une routine par défaut.

## Prochaine vague
- 230–234 : parité ancienne app/cible sur dashboard, héros, robots, ressources et navigation.
- 235–239 : OCR robots — contrat de données, anonymisation, corpus et critères de confiance.
- 240–244 : coach Cage/Tumulte — entrées disponibles, incertitudes et validation des recommandations.

Aucune donnée joueur ou Supabase modifiée, aucun secret touché, aucun build/test/Actions/APK. `main` intacte. Lots K et N réservés à la fin.
