# Audit parallèle — lots 4293–4312

## Périmètre
Sauvegardes locales du Coach et des profils, écritures concurrentes, génération des autosauvegardes, export/import ZIP et interruptions de processus.

## Vérifications effectuées

### Autosauvegarde des profils
- Chaque effet d'autosauvegarde capture l'identifiant du profil avant de préparer son snapshot.
- Une génération est allouée sous le verrou du coordinateur; la validation de génération et le commit SharedPreferences sont réalisés dans la même section exclusive.
- Une écriture plus ancienne qui arrive après une nouvelle génération est abandonnée.
- Les changements de profil et les restaurations invalident les générations en attente; l'import invalide à nouveau avant de libérer le verrou.
- Un échec du commit suspend les autosauvegardes et affiche une erreur au lieu de poursuivre avec un état supposé enregistré.
- L'annulation coroutine est renvoyée par le chemin d'erreur, plutôt que traitée comme une sauvegarde réussie.

### Sérialisation et sauvegardes ZIP
- Export et import utilisent le même verrou que les commits des profils et les migrations du Coach.
- L'export lit une seule photographie complète des préférences après migration des données Coach, évitant de combiner des clés issues de générations différentes.
- Les données du Coach de chaque profil sont chargées/migrées sous le verrou avant encodage de l'archive.
- L'import invalide les autosauvegardes en attente avant et après remplacement.
- Les préférences précédentes sont capturées avec leurs types exacts; en cas d'échec du commit, le rollback restaure les valeurs et types d'origine.
- Si le rollback échoue, les images nouvellement restaurées sont conservées pour éviter de casser des références dont l'état durable est incertain.

### Écritures de fichiers et reprise après interruption
- Les archives cloud sont créées dans le répertoire privé sans sauvegarde; le nettoyage ne vise que les ZIP générés et suffisamment anciens.
- Les captures restaurées sont d'abord écrites dans un fichier temporaire, synchronisées sur disque, vérifiées par SHA-256, puis renommées avant publication des références.
- Les snapshots cloud en attente utilisent AtomicFile, avec startWrite/finishWrite/failWrite, et des compteurs de génération/accusé de réception persistants.
- La lecture valide l'identité compte/profil, la génération, la taille et le JSON; les artefacts corrompus ne sont pas silencieusement remplacés.
- Les tests existants couvrent notamment les générations concurrentes, les imports qui invalident les écritures, la sérialisation des accès, le rollback, les interruptions simulées et la corruption des compteurs.

## Résultat
Aucun défaut nouveau suffisamment démontré dans ce périmètre. Aucun patch ni test redondant ajouté.

## Vérifications et limites
- Sources et tests existants relus sur `android/rebuild-from-main`.
- Les tests cités ont été inspectés, mais aucun test n'a été exécuté.
- Aucun lint, compilation, build, APK ou workflow GitHub Actions lancé; la campagne dynamique reste réservée à la fin de tous les audits.
- Aucune opération Supabase ni mutation de données utilisateur.
