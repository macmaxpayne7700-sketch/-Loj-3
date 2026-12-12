# Land of Jail — validation du transfert téléphone → tablette

Statut : plan préparatoire. Aucun test automatisé, APK ou essai physique n'est déclaré réussi par ce document.

## Objectif et règle de sécurité

Transférer les profils et leurs données du téléphone vers la tablette par une archive ZIP choisie avec le sélecteur de documents Android (SAF), sans PC ni câble USB. Conserver le téléphone et l'archive source intacts jusqu'à validation complète de la tablette.

Ne jamais désinstaller l'application, effacer ses données, ni écraser la sauvegarde source pendant cette campagne.

## Préparation

- [ ] Installer sur les deux appareils le même APK de test, provenant de la même version/commit.
- [ ] Vérifier que le téléphone contient bien les profils attendus et noter leurs noms.
- [ ] Noter le profil actif, les héros, robots, ressources, puissance, progression Forticlad, journaux Gorilla, événements/SvS, espace alliance, routines et captures.
- [ ] Vérifier que les captures importantes s'ouvrent encore sur le téléphone.
- [ ] Vérifier que la tablette peut ouvrir le sélecteur de fichiers et accéder au dossier où sera placé le ZIP.
- [ ] Prévoir assez d'espace libre sur la tablette.

## Essai A — export sur le téléphone

- [ ] Exporter une archive ZIP vers un emplacement accessible (par exemple Téléchargements).
- [ ] Attendre le message de réussite de l'export.
- [ ] Vérifier que le fichier ZIP existe et que sa taille n'est pas nulle.
- [ ] Ne pas modifier le téléphone après l'export si possible; si des données changent, refaire un export.

Acceptation : l'application confirme l'export uniquement après relecture du fichier et concordance SHA-256 avec l'archive préparée.

## Essai B — transfert sans ordinateur

- [ ] Envoyer le ZIP du téléphone vers la tablette par une méthode disponible (partage Android, service de fichiers ou stockage cloud).
- [ ] Vérifier sur la tablette que le ZIP est complet et accessible.
- [ ] Garder une seconde copie intacte du ZIP jusqu'à la fin des vérifications.

Acceptation : la tablette peut sélectionner le ZIP original sans erreur d'accès.

## Essai C — import sur la tablette

- [ ] Avant import, noter les profils déjà présents sur la tablette.
- [ ] Lancer l'import et sélectionner le ZIP transféré.
- [ ] Lire toute confirmation de remplacement avant de valider.
- [ ] Attendre la fin de l'import sans fermer l'application ni redémarrer l'appareil.
- [ ] Vérifier que les profils attendus apparaissent et que le bon profil est actif.
- [ ] Ouvrir les captures de plusieurs analyses, pas seulement leurs vignettes.
- [ ] Vérifier les routines et leurs minuteries, y compris les routines en pause.
- [ ] Vérifier les données du Coach, l'espace alliance et les journaux.
- [ ] Vérifier que les paramètres locaux et secrets propres à la tablette n'ont pas été remplacés.

Acceptation : toutes les données attendues sont visibles et les captures sont réellement ouvrables; aucun ancien profil tablette inattendu n'est mélangé au jeu de données source.

## Essai D — persistance

- [ ] Fermer normalement l'application.
- [ ] La rouvrir et contrôler de nouveau les profils, le profil actif, les routines et quelques captures.
- [ ] Redémarrer la tablette uniquement après ce premier contrôle, puis vérifier encore.
- [ ] Comparer la liste et les données avec les notes prises sur le téléphone.

Acceptation : les données restaurées survivent à la fermeture/réouverture et au redémarrage.

## Essai E — erreurs non destructives (à faire seulement avec une copie)

Ne jamais tester une archive volontairement altérée avec l'unique copie de sauvegarde.

- [ ] Faire une copie du ZIP.
- [ ] Tester une copie corrompue ou tronquée : l'import doit échouer sans remplacer les profils déjà présents.
- [ ] Tester une copie à laquelle une capture référencée manque : l'import doit échouer sans remplacer les profils déjà présents.
- [ ] Après chaque échec, vérifier que les profils tablette, le profil actif et les journaux sont inchangés.

Acceptation : erreur clairement signalée, état tablette préservé.

## Remontée utilisateur

Après l'essai, transmettre :
1. modèle/version Android du téléphone et de la tablette;
2. version de l'APK (commit affiché dans les informations de version si disponible);
3. réussite ou échec de l'export;
4. méthode de transfert du ZIP et taille du fichier;
5. réussite ou échec de l'import;
6. éléments absents ou différents (nom du profil, rubrique, capture);
7. résultat après fermeture/réouverture et après redémarrage;
8. texte exact de toute erreur, ou capture d'écran sans données sensibles.

## Limites de validation technique

Les tests unitaires/Robolectric ne prouvent pas le comportement de chaque fournisseur SAF, du stockage de chaque constructeur, ni la résistance à une coupure électrique. La simulation d'un échec réel de commit/rollback et les interruptions brutales nécessitent une campagne technique dédiée. L'essai sur les deux appareils reste indispensable avant de supprimer toute copie.


### Cas automatisé ajouté — échec après restauration d’une image

- Une archive peut contenir une image valide, puis présenter dans `profiles.json` une référence vers une autre image absente, avec le checksum du JSON recalculé.
- L’import doit échouer sans remplacer les profils, le profil actif ni le journal Gorilla de la tablette.
- Le fichier image que l’import venait de créer doit être supprimé ; les fichiers préexistants ne doivent pas être touchés.
- Test ajouté : `failedProfileReferenceAfterImageRestoreDeletesNewImagesAndPreservesTabletData()`.
- Ce test est écrit mais pas encore exécuté.


### Cas automatisé ajouté — conservation des captures préexistantes

- Une capture de l’archive peut déjà exister sur la tablette et être vérifiée par son SHA-256.
- Si l’import échoue ensuite sur une référence de capture absente, le nettoyage ne doit pas supprimer cette capture préexistante.
- Le test vérifie également que les profils et le profil actif de la tablette restent inchangés.
- Test ajouté : `failedImportKeepsPreexistingVerifiedImageEvenWhenProfileReferenceIsInvalid()`.
- Test écrit, non exécuté.


### Nettoyage de démarrage — appel unique

- La revue a trouvé deux appels au même nettoyage d’images orphelines : un depuis `MainActivity.onCreate` et un dans le `LaunchedEffect` initial de l’application Compose.
- Le nettoyage reste exécuté une seule fois depuis le `LaunchedEffect`, sur `Dispatchers.IO`, avec gestion d’erreur visible dans l’application.
- L’appel redondant de `MainActivity` et ses imports coroutine inutilisés ont été retirés. Cela évite de scanner deux fois les mêmes fichiers au lancement sans retirer la récupération après interruption.
- Commits : `6263c2c`, `6164dcf`. Non exécuté / non validé sur appareil.

### Cas automatisé ajouté — captures identiques partagées entre profils

- Deux profils peuvent référencer deux fichiers source distincts contenant exactement les mêmes octets d'image.
- L'export doit stocker une seule entrée image dans le ZIP, puis l'import doit faire pointer les deux analyses vers le même fichier restauré vérifié.
- Test ajouté : `identicalScreenshotBytesAcrossProfilesAreArchivedOnceAndRestoredForBoth()`.
- Test écrit, non exécuté.

### Lot AS — nettoyage strict des fichiers temporaires

- Le contrôle a révélé que le nettoyage supprimait tout fichier `.tmp` trouvé dans le dossier privé des captures, même si son nom ne correspondait pas au protocole de restauration.
- Le nettoyage ne supprime désormais que les fichiers temporaires portant exactement une empreinte SHA-256 de 64 caractères suivie de `.tmp`.
- Le test de nettoyage vérifie en plus qu'un ZIP sans rapport dans le cache et un fichier temporaire sans nom d'empreinte sont conservés.
- Test ajouté/modifié, non exécuté.

### Lot AT — échec d'écriture SAF pendant l'export

- Nouveau test : `failedSafExportRemovesItsStagedArchiveAndPreservesUnrelatedCacheFiles()`.
- Il construit une archive temporaire valide, force ensuite l'échec d'écriture vers une URI de répertoire, puis vérifie que le ZIP temporaire est supprimé et qu'un fichier ZIP sans rapport reste intact.
- Test écrit, non exécuté.


### Lot AU — remplacement des données Coach propres aux profils

- Nouveau test : `zipRestoreReplacesPerProfileCoachDataAndRemovesTabletOnlyProfiles()`.
- Il exporte deux profils avec leurs données Coach et leurs marqueurs de migration, simule ensuite sur la tablette des données Coach propres à un troisième profil absent de l'archive, puis importe le ZIP.
- Acceptation : les données et marqueurs des deux profils du téléphone sont restaurés, les clés Coach propres au profil tablette sont supprimées, et le profil actif correspond à l'archive.
- Test écrit, non exécuté.


### Lot AV — conservation des données Coach si l'import ZIP échoue

- Le test `failedProfileReferenceAfterImageRestoreDeletesNewImagesAndPreservesTabletData()` vérifie maintenant aussi que les objectifs de progression, les données Coach propres au profil tablette et leur marqueur de migration restent inchangés quand une référence de capture invalide fait échouer l'import.
- Cela couvre explicitement la non-modification des préférences de progression de la tablette avant la validation complète de l'archive.
- Test écrit, non exécuté.


### Lot AX — suppression du ZIP temporaire après import rejeté

- Nouveau test : `rejectedImportRemovesItsStagedSourceArchive()`.
- Il fournit un fichier qui n'est pas un ZIP, vérifie que l'import échoue sans modifier les profils ni le profil actif de la tablette, puis vérifie que le fichier temporaire privé `loj-import-check-*.zip` créé pendant la lecture est supprimé.
- Test écrit, non exécuté.

### Lot AY — confirmation d’import exhaustive

- La boîte de confirmation avant ouverture du sélecteur ZIP énumère désormais explicitement les données remplacées : profils, historiques, captures, Coach, routines, préparation SvS et données d’alliance prises en charge.
- Elle précise que l’authentification et les autres préférences locales propres à la tablette sont conservées.
- Objectif : éviter qu’un utilisateur confirme sans comprendre que l’import remplace aussi les routines et progressions, et pas uniquement les profils visibles.
- Commit UI : `d6fc084`. Vérification visuelle et test UI encore nécessaires.

### Lot AZ — contrat réel de l’export et migration Coach

- Le commentaire de l’export précise maintenant l’exception à la lecture seule : une migration Coach ponctuelle peut déplacer des données historiques validées vers le stockage actuel afin de les inclure dans le ZIP.
- Les autres données joueur et préférences locales ne sont pas modifiées par l’export.
- Le test `progressionCoachLegacyProfileIsMigratedAndTransferredByZip()` couvre le transfert/migration ; non exécuté.
- Commit documentation du code : `0ae8b4e`.

### Lot BA — archive ZIP tronquée après ses entrées

- La lecture avec `ZipInputStream` pouvait parcourir des entrées locales sans démontrer que la fin de l’archive ZIP (central directory / end-of-central-directory) était présente.
- L’import valide maintenant d’abord le conteneur avec `ZipFile`, puis conserve la lecture bornée et les contrôles de contenu/checksum existants.
- Test ajouté : `truncatedZipCentralDirectoryIsRejectedWithoutReplacingTabletProfiles()`. Il retire le terminateur ZIP d’une archive et vérifie le rejet ainsi que la conservation des profils et du profil actif tablette.
- Commits code/test : `859990a`, `b4328ed`. Test écrit, non exécuté.

### Complément lot BA — nettoyage après rejet du ZIP tronqué

- Le même test vérifie maintenant que le fichier source temporaire `loj-import-check-*.zip` est supprimé après le rejet du central directory absent, en plus de préserver les profils et le profil actif de la tablette.
- Commit test complémentaire : `1ea0426`. Test non exécuté.


### Lot BB — fixture de doublons réellement valide

- La revue des tests a trouvé que `exportRejectsDuplicateProfileIdsBeforeTouchingDestination()` utilisait `same-id`, un identifiant de 7 caractères alors que le contrat exige au moins 8 caractères.
- Le test pouvait donc réussir en déclenchant le rejet d'identifiant invalide, sans atteindre le contrôle de doublon.
- La fixture utilise maintenant `same-id01` pour les deux profils : l'identifiant est valide isolément et seul le doublon doit provoquer le rejet.
- Commit : `fa7687480b8f74f75fedd459e45a9c83443a98ca`.
- Test corrigé mais non exécuté ; aucun build ni workflow Actions lancé.


### Lot BC — empêcher les restaurations ZIP concurrentes dans l’interface

- La revue de `LandsOfJailApp.kt` a montré que l’écran pouvait rouvrir le menu d’import pendant qu’une première restauration était encore en cours (lecture ZIP, commit puis rechargement Compose).
- Ajout de l’état `isBackupImporting`, activé dès le retour du sélecteur SAF et libéré dans un `finally` après le traitement et le rechargement UI.
- Le callback refuse un second import si un import/export est déjà actif ou si les sauvegardes automatiques sont déjà suspendues. Les actions d’import, export et adoption sont désactivées pendant la restauration.
- En cas d’échec du rechargement UI après un commit réussi, l’autosave reste suspendu comme auparavant ; le verrou d’import est néanmoins libéré, et la condition `pauseProfileAutosave` empêche de lancer un nouvel import sur un état mémoire périmé.
- Commits UI : `d83cc4f`, puis reformatage du bloc de traitement `d09be21`.
- Vérification statique uniquement ; test UI, compilation et appareil non exécutés.


### Complément BC — callbacks SAF croisés export/import

- La vérification du cycle SAF complet a révélé un cas restant : l’utilisateur peut ouvrir un sélecteur d’export, puis démarrer un import depuis un autre retour d’activité (ou l’inverse). Les boutons désactivés ne protègent pas un sélecteur déjà ouvert.
- Le callback d’export refuse maintenant de démarrer si un import, une suspension d’autosave ou une adoption est en cours.
- Le callback d’import refuse maintenant de démarrer si une adoption est active ou si le mutex d’export est déjà pris, en plus des gardes existantes.
- Cela ferme la course au niveau du retour SAF, avant tout accès au ZIP et avant toute mutation des profils.
- Commit UI : `a7a4af55c4e0ddbabf207c909dc222b06408b5cc`.
- Contrôle statique seulement ; compilation et tests restent à faire lors de la passe finale.


### Complément SAF — exclusivité pendant l'ouverture du sélecteur

- L'interface maintient maintenant un verrou tant que le sélecteur Android de document est ouvert, avant même que l'URI soit retournée.
- Pendant ce délai, les actions export, import et adoption doivent rester indisponibles afin d'éviter deux parcours SAF concurrents.
- À tester sur appareil : ouvrir le sélecteur d'export puis annuler ; vérifier que le menu redevient utilisable. Refaire avec le sélecteur d'import, puis sélectionner un ZIP et vérifier que l'import démarre normalement. Vérifier enfin qu'un export et un import ne peuvent pas être lancés simultanément.
- Le verrou doit être libéré aussi bien après annulation qu'après sélection d'un document.
- Commit UI : `44b3087`. Contrôle statique effectué ; test UI, compilation et essai réel SAF non exécutés.


### Complément SAF — échec du lancement du sélecteur

- Si Android refuse le lancement du sélecteur (exception immédiate du launcher), le verrou d'interface doit être libéré sans attendre un callback qui ne viendra pas.
- Le parcours d'adoption doit aussi effacer l'identifiant de profil temporaire afin qu'une tentative suivante ne réutilise pas un profil périmé.
- Le code réinitialise désormais le verrou et expose le message d'erreur dans l'interface pour les trois lancements (import, export, adoption).
- Vérification statique seulement ; simulation d'un échec du launcher et compilation restent à faire.
- Commit : `3f189cc`.


### Revue globale de cohérence ZIP / SAF — 12 décembre 2026

Relecture croisée du chemin d’export, de l’import transactionnel, du nettoyage de reprise et des callbacks Android SAF. Aucun nouveau défaut de code confirmé pendant cette passe ; aucune correction supplémentaire n’a été faite pour éviter de modifier inutilement un parcours déjà durci.

Contrôles statiques confirmés :
- Export construit d’abord l’archive dans le cache privé, ferme le ZIP, contrôle sa taille, puis compare le SHA-256 du fichier écrit via SAF avec celui du fichier préparé avant de déclarer l’export réussi.
- Import borne les octets physiques et décompressés, valide le conteneur ZIP et son répertoire central, contrôle les noms/duplicats/tailles, puis les SHA-256 du manifeste et des images.
- Les images sont écrites dans des fichiers temporaires, synchronisées sur disque et vérifiées avant renommage ; les profils ne sont publiés qu’après validation complète.
- Le remplacement des préférences est atomique via `commit()`. Le retour arrière reprend un snapshot cohérent des préférences concernées ; si le rollback échoue, les images nouvellement restaurées sont conservées pour récupération.
- Le verrou commun sérialise import, export, autosauvegardes et nettoyage ; les générations d’autosauvegarde sont invalidées avant et après l’import.
- Le nettoyage au démarrage ne supprime que les fichiers temporaires et images orphelines correspondant aux formats privés attendus ; il s’abstient si les profils ne peuvent pas être relus.
- Les retours SAF import/export/adoption libèrent le verrou d’interface à la sélection ou à l’annulation, revalident les opérations concurrentes au retour du sélecteur et réinitialisent l’état si le lancement du sélecteur échoue.

Limites restantes avant validation finale :
- Les tests unitaires/Robolectric déjà ajoutés restent à exécuter avec la compilation Android ; aucun workflow Actions n’a été lancé pendant cette revue.
- Les scénarios de panne réelle du fournisseur SAF, d’arrêt brutal du processus pendant l’écriture/commit et d’échec forcé du rollback ne sont pas encore simulés sur appareil.
- Le parcours complet téléphone → fichier ZIP → tablette, avec contrôle du nombre de profils, captures, Coach, routines, données SvS et espace alliance, reste à effectuer sur les deux appareils.
- Après génération de l’APK final seulement, l’utilisateur fera ce test réel ; aucune demande de test anticipée.

Cette revue est statique : elle ne vaut ni compilation réussie ni validation sur appareil.


### Précontrôle statique de la chaîne APK Release — 12 décembre 2026

Inspection de `.github/workflows/android-apk.yml` et de `android/app/build.gradle.kts`, sans déclencher le workflow.

Éléments confirmés dans la configuration :
- Déclenchement manuel uniquement (`workflow_dispatch`) et garde qui limite le job à `android/rebuild-from-main`.
- Environnement Java 17, Android SDK / Build Tools 35 et Gradle 8.11.1 ; cohérent avec AGP 8.8.0.
- Le keystore, son mot de passe, l’alias et le mot de passe de clé sont obligatoires ; l’étape de préparation vérifie le Base64 et l’alias avant les tâches Gradle.
- Ordre prévu : tests unitaires Release, lint Release, compilation APK Release, puis vérification apksigner, zipalign, métadonnées et SHA-256.
- Le modèle OCR russe et sa licence sont récupérés depuis un commit amont épinglé, puis vérifiés par taille et empreinte Git blob avant d’être intégrés aux assets.
- Firebase reste optionnel si `google-services.json` n’est pas présent ; aucune clé Firebase n’est nécessaire pour compiler le parcours local de transfert ZIP.
- Les artefacts de rapports et l’APK signé sont publiés séparément ; les anciennes APK sont nettoyées seulement après publication de la nouvelle.

Points qui ne peuvent pas être certifiés sans exécution :
- Résultat réel des tests, de lint, de la compilation et de la signature Release.
- Présence et validité des quatre secrets GitHub dans le dépôt cible, et correspondance du certificat avec l’APK déjà installé sur les appareils.
- Disponibilité réseau effective du modèle OCR épinglé au moment du build.

Décision : la chaîne est configurée pour une exécution contrôlée et manuelle. Ne pas lancer avant que la revue statique du code et des tests soit terminée ; une seule exécution complète sera alors utilisée pour tests, lint, compilation et publication de l’APK.



### Lot BF — cohérence du résultat d’import ZIP

- La revue croisée a détecté que le constructeur commun `Report` exigeait cinq champs, alors que le chemin d’import n’en renseignait que trois. Cela aurait empêché la compilation Kotlin.
- Les deux champs réservés à l’export (`verifiedArchiveSha256` et `profileFingerprints`) ont maintenant des valeurs par défaut neutres pour un rapport d’import : chaîne vide et map vide. L’export continue de renseigner explicitement ses preuves SHA-256 et ses empreintes de profils.
- Le test de restauration ZIP vérifie désormais que le rapport d’import conserve la date du manifeste et ne prétend pas fournir une preuve d’export ou des empreintes d’adoption.
- Commits code/test : `a98948a`, `f979a9c`, `6b658a6`.
- Correction statique uniquement : tests, compilation, lint et Actions non exécutés.



### Lot BG — type du SHA-256 vérifié à l’export

- La relecture SHA-256 retourne un couple `(taille, empreinte)`, mais l’export affectait le couple entier au champ qui attend uniquement l’empreinte texte.
- L’affectation utilise maintenant le second élément du résultat, tout en conservant la comparaison du couple complet (taille + empreinte) entre le ZIP préparé et celui relu via SAF.
- Le test d’export existant vérifie que le rapport expose bien une empreinte hexadécimale de 64 caractères et que cette empreinte détecte une modification ultérieure du ZIP.
- Commit code : `a8dbac0`. Test existant renforcé par le contrôle déjà présent ; aucun test exécuté.
- Compilation, lint et Actions restent en attente de la passe finale groupée.


### Lot BH — revue du verrou commun et des scénarios de régression

- Relecture croisée de `BackupStorageCoordinator`, de l'import transactionnel, du nettoyage de reprise et des tests associés.
- Confirmé statiquement : import/export/nettoyage partagent le même verrou réentrant ; les générations d'autosauvegarde sont invalidées sous ce verrou avant et après l'import ; le nettoyage des fichiers orphelins ne s'exécute pas en parallèle d'une transaction ZIP.
- Contrôlé les fixtures critiques : archive de routine volontairement altérée avec checksum recalculé, identifiants dupliqués valides isolément, ZIP sans fin de répertoire central, et conservation des données tablette en cas de rejet.
- Aucun nouveau défaut confirmé pendant cette passe ; aucune modification de code effectuée.
- Les tests restent à exécuter. Cette revue ne remplace ni compilation, ni lint, ni validation SAF sur téléphone/tablette.


### Lot BI — revue statique des services Android et de la capture ponctuelle

- Relecture du manifeste, de `UsageStatsDetector` et du cycle de vie de `GameForegroundMonitorService`.
- Contrôlé : permission Usage Access vérifiée au démarrage et pendant le polling, arrêt si révocation ou `SecurityException`, service déclaré avec les types foreground spéciaux et MediaProjection, consentement système séparé, capture unique protégée contre les demandes simultanées.
- Vérifié le cycle de libération du VirtualDisplay, de l'ImageReader et de MediaProjection sur les chemins timeout, erreur, arrêt système et fin de capture ; le JPEG est écrit en fichier temporaire synchronisé puis renommé avant publication dans la file durable.
- Les tests unitaires couvrent l'état des événements foreground et le parseur/nettoyage de la file de captures ; les scénarios réels Android (permissions, projection, overlay et retour depuis le jeu) restent à valider sur appareil après APK.
- Aucun nouveau défaut confirmé pendant cette passe ; aucun code modifié. Tests/build/lint/Actions non exécutés.


### Lot BJ — revue des helpers et tests de capture

- Relecture de `ScreenCaptureConsentActivity`, du parseur de file, du nettoyage des fichiers temporaires et des tests Robolectric associés.
- Contrôlé : URI de file limitée au schéma file, conservation des lignes valides même si une autre entrée est corrompue, suppression de la source uniquement si elle appartient au dossier privé `files/captures`, exclusion des JPEG finalisés et des fichiers récents du nettoyage.
- Le profil actif est capturé au lancement du consentement système puis transmis au service, ce qui évite de rattacher une capture au profil sélectionné ultérieurement.
- Les tests couvrent les URI legacy, entrées JSON mixtes, types inattendus, fichiers temporaires anciens/récents et refus de suppression hors dossier privé.
- Aucun nouveau défaut confirmé ; aucun code modifié. Tests/build/lint/Actions non exécutés.


### Lot BK — cohérence Gradle, dépendances et ressources OCR

- Relecture statique de `android/app/build.gradle.kts`, `android/build.gradle.kts` et `android/settings.gradle.kts`.
- Versions cohérentes sur le papier : Android Gradle Plugin 8.8.0, Kotlin 2.1.0, cible Java 17, compile/target SDK 35 et dépendances Compose/AndroidX déclarées via BOM ou versions explicites.
- Le modèle Tesseract russe est téléchargé depuis un commit amont épinglé ; la taille et le SHA-1 Git blob du modèle et de sa licence sont contrôlés avant inclusion dans les assets. La tâche est rattachée à `preBuild`.
- Firebase reste conditionnel à la présence de `google-services.json`, ce qui ne bloque pas la compilation des fonctions locales si ce fichier n'est pas fourni.
- Aucun défaut de configuration confirmé par cette lecture statique. La résolution réelle des dépendances, l'accès réseau au modèle, la compilation et les tests restent à confirmer par la passe finale unique ; aucune tâche Gradle ni Action n'a été lancée.


### Lot BL — inventaire des workflows Android et périmètre des tests CI

- Vérification des workflows présents : `android-apk.yml` et `nightly-android-checks.yml` sont tous deux actifs mais déclenchés uniquement par `workflow_dispatch` ; aucun déclenchement planifié nocturne n'est configuré malgré le nom du second fichier.
- Les deux workflows sont limités à `android/rebuild-from-main`. Le workflow APK Release exécute `testReleaseUnitTest`, puis `lintRelease`, puis `assembleRelease` signé et vérifié. Le workflow de contrôle distinct compile un APK debug après `testDebugUnitTest` ; il ne doit pas être choisi pour produire l'APK destiné au transfert.
- Aucun des deux workflows ne lance `connectedAndroidTest` : le test instrumenté UI n'est donc pas couvert par la passe CI prévue. Les tests Robolectric/unitaires sont inclus dans les tâches unitaires, mais leur réussite reste à démontrer par exécution.
- La chaîne Release conserve l'APK précédent en cas d'échec avant publication ; le nettoyage des artefacts historiques est placé après publication réussie.
- Décision opérationnelle : utiliser uniquement `Compiler APK Android` pour la validation finale et l'APK signé ; ne pas lancer le workflow debug en parallèle. Aucune Action n'a été lancée pendant cette revue.


### Lot BM — fiabilisation du prérequis Android SDK dans le workflow Release

- Défaut confirmé dans `.github/workflows/android-apk.yml` : si `sdkmanager` n'était pas trouvé, le script ignorait silencieusement l'installation des plateformes/outils et poursuivait jusqu'à une erreur Gradle ou de vérification APK moins explicite.
- Correction : échec immédiat et explicite si le SDK, `sdkmanager`, les licences ou l'un des outils requis (`apksigner`, `zipalign`, `aapt`) sont absents. L'installation des composants Android 35 est désormais une condition obligatoire avant compilation.
- Aucun test/build/workflow déclenché ; correction vérifiée par comparaison statique du YAML uniquement.


### Lot BN — revue adoption locale vers compte et intégrité du ZIP

- Relecture statique de `ProfileOwnershipAdoption`, `ProfileOwnershipRegistry` et `ProfileOwnershipStore` en regard du flux ZIP.
- Confirmation : l'adoption exige une confirmation explicite, une session relue sous verrou, la relecture du ZIP et la concordance de l'empreinte du profil ; un profil appartenant à un autre compte est bloqué ; l'écriture du marqueur est validée par `commit()` avant d'annoncer le succès.
- Les marqueurs absents restent compatibles avec les anciens profils locaux ; un registre corrompu bloque les opérations sensibles au lieu d'autoriser la synchronisation.
- Aucun défaut supplémentaire confirmé ; aucune modification du code nécessaire pour ce lot.
- Revue statique seulement : tests, compilation et appareil restent à faire lors de la validation finale.


### Lot BO — contrôles physiques du ZIP et preuve de sauvegarde relue

- Revue croisée de `MaxBytesInputStream`, de l'export SAF et des tests associés.
- Confirmé : la limite s'applique aux octets physiques du fichier, y compris au remplissage après les entrées ZIP ; `skip()` et mark/reset ne permettent pas de contourner le compteur ; l'export est d'abord assemblé dans le cache privé, puis relu depuis l'URI SAF et comparé (taille + SHA-256) avant d'être déclaré réussi.
- Les tests statiques couvrent dépassement avec octets finaux, limite zéro, plages de lecture invalides, skip, mark/reset et relecture d'un ZIP modifié après export.
- Aucun défaut additionnel confirmé dans ce périmètre. Tests présents mais non exécutés ; validation Android réelle toujours différée à la passe Release finale.


### Lot BP — relecture SAF, URI de document et reprise UI après import

- Revue croisée du sélecteur Android SAF dans `LandsOfJailApp.kt`, de `PlayerProfileBackupArchive.kt` et des tests ZIP.
- Import : le sélecteur utilise `OpenDocument` avec les types ZIP/octet-stream ; l'URI est consommée immédiatement par le traitement d'import, qui copie le flux dans un ZIP temporaire privé avant toute analyse. Aucun accès différé à cette URI n'est requis après l'import.
- Export : le document créé par `CreateDocument` est écrit depuis un ZIP préparé dans le cache privé, puis relu via le fournisseur SAF ; `digestStream` ferme bien le flux et compare taille + SHA-256.
- Retour UI : les opérations concurrentes sont recontrôlées au retour du sélecteur ; l'import bloque les autosauvegardes, recharge les profils après commit et conserve la pause si le rechargement échoue, afin d'éviter l'écrasement par un ancien état mémoire.
- Échec ou annulation du sélecteur : les états d'interface sont réinitialisés ; les erreurs de lancement sont remontées. Les URI ne sont pas conservées pour un usage ultérieur, donc aucune permission persistante supplémentaire n'est nécessaire dans ce flux.
- Aucun défaut supplémentaire confirmé ; aucun changement Kotlin nécessaire pour ce lot. Tests, compilation, fournisseur SAF réel et appareil restent à valider pendant la passe finale.


### Lot BQ — couverture explicite de tous les champs du profil dans le ZIP

- Comparaison du modèle `SavedPlayerProfile` avec le payload sérialisé : identité, langue/rôle, analyses, héros, robots, ressources, puissance, progression Forticlad (bâtiments + laboratoire), historiques Gorilla/événements, espace alliance, identifiant d'alliance, cases SvS et objectifs sont tous inclus par la sérialisation du profil complet.
- Le test de round-trip ZIP principal a été renforcé pour vérifier explicitement langue/rôle, héros, robots, ressources numériques, puissance, niveau/bâtiment/laboratoire Forticlad, en plus des champs déjà contrôlés (alliance, événements, SvS, objectifs, images et Gorilla).
- Modification de test uniquement : `PlayerProfileBackupArchiveTest.kt`. Le code de production n'a pas été modifié.
- Test ajouté mais non exécuté ; compilation et validation sur appareil restent en attente de la passe finale.


### Lot BR — revue statique finale du lecteur ZIP et du rollback

- Relecture croisée du lecteur d'archive, du commit des préférences et du nettoyage après interruption.
- Le ZIP source est d'abord copié en cache privé sous une limite physique de 160 Mio ; le flux borné contrôle aussi les octets après la fin logique des entrées ZIP.
- Le conteneur est ensuite validé par `ZipFile` (central directory/EOCD), puis chaque entrée est contrôlée : nom autorisé, absence de doublon, limite individuelle, total décompressé, SHA-256 et correspondance exacte avec le manifeste.
- Les captures sont vérifiées par empreinte, écrites dans un fichier temporaire synchronisé, relues, puis renommées avant le commit des références de profil.
- Si le commit des préférences échoue, le code restaure le snapshot précédent ; si le rollback échoue également, les nouvelles images sont conservées pour récupération au prochain démarrage.
- Le nettoyage au démarrage ne supprime que les ZIP temporaires aux préfixes connus et les images restaurées orphelines ; il s'interrompt prudemment si les profils ne peuvent pas être décodés.
- Aucun défaut supplémentaire confirmé dans cette revue statique. Les scénarios de panne SharedPreferences, arrêt brutal et fournisseurs SAF restent à exécuter/valider ; aucune compilation ni aucun test n'a été lancé.


### Lot BS — synchronisation des routines et restauration

- Revue de `ResourcesScreen.kt` et de `BackupStorageCoordinator.kt` : les routines ont leur propre compteur de génération ; une sauvegarde ancienne ne peut être validée si une génération plus récente ou une restauration l'a invalidée.
- La génération est allouée sous le verrou commun ; l'écriture durable `commit()` est effectuée sous le même verrou et vérifie que la génération est toujours la dernière.
- L'import invalide les écritures en attente avant et après la transaction ; l'écran garde l'autosave suspendu pendant le rechargement, puis incrémente la génération de restauration pour forcer le rechargement des routines depuis les préférences restaurées.
- Revue statique seulement : aucune exécution de test, compilation, workflow Actions ou essai sur appareil. Aucun défaut additionnel confirmé dans ces chemins.


### Lot BT — couverture des tests de restauration et des données transférées

- Inventaire de `PlayerProfileBackupArchiveTest` : restauration multi-profils et captures, timers personnalisés/en pause, effacement des anciennes données locales absentes de la source, progression Coach, migration historique, données Alliance compatibles, protection des secrets locaux, limites/identités/horodatages, ZIP tronqué/doublons/traversée de chemins, intégrité des images et nettoyage des fichiers temporaires.
- Contrôle croisé de `BackupStorageCoordinatorTest` : invalidation des générations profil/routines, sérialisation des transactions et attente du verrou pendant import.
- Contrôle de `RoutineStateRecoveryTest` : JSON malformé, doublons, champs invalides et types inattendus sont mis en quarantaine sans écrasement silencieux.
- Les tests de câblage Alliance vérifient explicitement que la synchronisation du roster cloud est distincte de l'archive complète de transfert local.
- Lacune restante à couvrir/valider : panne forcée de `SharedPreferences.commit()` et arrêt brutal du processus pendant la transaction ; la revue du code de rollback existe, mais ces injections de panne ne sont pas démontrées par les tests actuels.
- Aucun test n'a été exécuté et aucun build/workflow n'a été lancé.


### Lot BU — parcours Android SAF et coordination des sélecteurs

- Revue des contrats SAF : `CreateDocument(application/zip)` pour l'export et `OpenDocument()` pour l'import ; le flux importe depuis l'URI retournée et l'export écrit puis relit le document choisi pour vérifier taille et SHA-256.
- Les sélecteurs sont protégés par `isBackupPickerOpen`; l'état est libéré au retour/cancel, et les exceptions de lancement réinitialisent aussi les gardes.
- Au retour du sélecteur, import/export revalident les activités concurrentes (analyses, captures partagées, staging, autre import/export) avant d'agir ; les opérations concurrentes sont sérialisées par mutex et verrou de stockage.
- Les captures d'écran utilisent un flux séparé `OpenMultipleDocuments` et tentent de prendre la permission persistante de lecture ; l'archive de transfert n'en dépend pas car ses images sont copiées dans l'espace privé et incluses dans le ZIP.
- Aucun défaut supplémentaire confirmé dans ce parcours statique. La compatibilité réelle des fournisseurs SAF, les annulations et les interruptions restent à valider sur appareil après production de l'APK.
- Aucun test/build/Actions exécuté.


### Lot BV — inventaire des données de progression et frontière des secrets

- Contrôle croisé du modèle `ProgressionPlayerProfile` et du sérialiseur d'archive : les préférences Coach par profil (`progression_profile_<id>` et marqueurs de migration), objectifs, niveaux, stocks, observations du calculateur et données Forticlad sont inclus dans le snapshot local de progression.
- Les préférences de progression locales globales (objectifs de puissance/troupes/ressources et cases de préparation SvS) sont également incluses ; à l'import, les anciennes clés de progression présentes sur la tablette sont retirées avant d'appliquer le snapshot source, y compris lorsque le snapshot est vide.
- La liste d'exclusion distingue les données de progression des autres préférences ; le filtre de clés sensibles s'applique aussi à l'export générique et à la validation à l'import. Les jetons et données d'authentification ne sont pas transférés.
- Les données Coach legacy sont migrées vers le stockage courant sous verrou avant capture ; les données malformées font échouer l'export au lieu de produire une sauvegarde incomplète.
- Aucun écart confirmé dans cette correspondance statique. La preuve finale reste l'exécution des tests et la comparaison sur deux appareils.
- Aucun test/build/Actions exécuté.


### Lot BW — contrôle transactionnel de la restauration et reprise après échec

- Relecture du chemin d'import après extraction : toutes les images référencées sont vérifiées par SHA-256, écrites dans des fichiers temporaires, synchronisées sur disque, relues puis renommées avant publication des références de profil.
- Les références d'image externes au ZIP sont rejetées ; chaque référence d'archive doit correspondre à une entrée restaurée.
- L'import prend un snapshot unique des préférences précédentes, prépare une seule transaction SharedPreferences et utilise `commit()` avant d'annoncer le succès.
- En cas d'échec du commit, le code restaure profils, profil actif, journaux, routines, préférences de progression et marqueurs de migration ; si le rollback échoue également, les nouvelles images sont conservées pour éviter de casser des références potentiellement déjà persistées.
- En cas d'exception avant commit, les images nouvellement créées sont supprimées. Les images déjà présentes ne sont ni écrasées ni supprimées.
- Les contrôles statiques ne permettent pas de prouver la résistance à une coupure d'alimentation/processus au milieu de l'opération ni un échec réel de SharedPreferences. Ces deux scénarios restent explicitement à tester/injecter avant de déclarer la restauration entièrement validée.
- Aucun défaut de code confirmé dans ce lot ; aucun test/build/Actions exécuté.


### Lot BX — couverture des cas de remplacement et de compatibilité ZIP

- Relecture croisée des tests d'archive : migration Coach legacy et absence de données Coach, remplacement des données Coach par profil, suppression des profils uniquement présents sur la tablette, remplacement des objectifs/SvS, effacement des routines et données legacy absentes, conservation des préférences locales et secrets de l'appareil cible.
- Les scénarios de compatibilité contrôlent aussi l'identifiant d'alliance absent (ne pas reprendre celui de la tablette), les références d'images manquantes/externes, les archives modifiées, les entrées ZIP dupliquées et les archives tronquées.
- Les tests vérifient la conservation des données tablette sur plusieurs erreurs d'import et la suppression des images créées uniquement pour une restauration rejetée.
- Deux lacunes restent : pas de test d'injection fiable d'un échec de `SharedPreferences.commit()`, ni de test instrumenté simulant la mort du processus entre publication des images et commit des profils. Ces tests sont à ajouter ou à couvrir par un protocole instrumenté avant validation finale ; les contrôles unitaires existants ne prouvent pas ces deux propriétés.
- Revue de sources et tests uniquement : aucun test, compilation, lint ni workflow Actions lancé.


### Lot BY — cohérence après import et rechargement Compose

- Relecture du callback SAF d'import et de `reloadProfilesAfterBackupRestore()` : le document sélectionné est traité sur IO, les autosaves restent suspendus pendant l'import et le rechargement, les générations d'autosave sont invalidées, et l'écran reprend les profils, profil actif, langue, rôle, héros, robots, ressources, puissance, Forticlad, événements, SvS, objectifs, historique Gorille et espace alliance.
- Le rechargement vérifie à nouveau les données persistées avant de publier l'état Compose. Si le rechargement échoue après un import validé, l'autosave reste volontairement suspendu et le message demande de fermer puis relancer l'application ; cela évite qu'un ancien état mémoire écrase la sauvegarde restaurée.
- Les routines sont rechargées par `ResourcesScreen` au moyen de `backupRestoreGeneration`, pendant que l'autosave est suspendu.
- Les migrations post-import (anciens objectifs/SvS et identifiant d'alliance) utilisent des commits distincts après le commit transactionnel principal. En cas d'échec, l'écran reste en mode protégé ; ce chemin doit être inclus dans les tests de panne et dans le test appareil.
- Aucun défaut certain supplémentaire trouvé en revue statique. Aucun test, compilation, lint ni workflow Actions lancé.


### Lot BZ — parité entre le modèle joueur et le ZIP

- Comparaison du modèle `SavedPlayerProfile` avec le payload sérialisé du ZIP : identité/nom, langue et rôle, analyses/captures, héros, robots, ressources, puissance, niveau et bâtiments Forticlad, laboratoire Forticlad, historique Gorille par profil, événements, espace alliance, identifiant cloud d'alliance, cases SvS et trois objectifs sont tous des champs du profil sérialisé.
- Le payload d'archive ajoute le profil actif, l'historique Gorille global, les préférences historiques compatibles, les routines et les préférences locales du Coach/progression. La configuration JSON utilise `encodeDefaults = true` et `ignoreUnknownKeys = true`, ce qui conserve les valeurs par défaut à l'export et permet une lecture tolérante aux champs futurs inconnus.
- Aucune divergence de champ entre le modèle courant et le payload ZIP n'a été constatée lors de cette comparaison statique. Cela ne remplace pas un aller-retour export/import exécuté sur deux appareils.
- Aucun test, build, lint ni workflow Actions lancé.


### Lot BAA — cohérence du conteneur ZIP et intégrité des références

- Relecture croisée export/import : l'export inscrit le nombre d'images, les empreintes SHA-256 des fichiers et des profils, puis relit le document SAF et compare le SHA-256 de l'archive entière avant de déclarer l'export réussi.
- À l'import, le nombre d'images du manifeste est comparé aux entrées réelles ; la liste des entrées doit correspondre exactement aux clés du manifeste ; chaque entrée est contrôlée par SHA-256 ; chaque image doit porter un nom dérivé de son SHA-256 et chaque référence d'analyse doit pointer vers une image embarquée. Une image référencée absente bloque l'import avant remplacement des profils.
- Le ZIP est d'abord borné et copié en cache, puis son répertoire central est validé par `ZipFile` avant lecture des entrées ; limites physiques, nombre d'entrées, taille par entrée et taille agrégée sont contrôlés. Les tests existants couvrent notamment une image référencée absente avec manifeste recalculé et la préservation des données de la tablette.
- Les empreintes de profils et le SHA-256 d'archive sont des preuves d'export destinées au parcours de confirmation/adoption ; le rapport d'import ne les présente pas comme des preuves d'export.
- Aucun défaut supplémentaire confirmé dans ce contrôle statique. Reste impératif : exécuter les tests automatisés et le transfert réel entre les deux appareils ; les scénarios de panne SharedPreferences et d'arrêt brutal restent à renforcer.
- Aucun test, build, lint ni workflow Actions lancé.
