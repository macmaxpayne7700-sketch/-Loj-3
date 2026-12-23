# État courant vérifié — 23/12/2026

Ce bloc fait foi pour le statut actuel. Les notes historiques ci-dessous décrivent les lots au moment où ils ont été écrits et peuvent contenir des statuts devenus obsolètes.

- Branche active : `android/rebuild-from-main`, commit `31a06b77a9a9c3c688b448852ca701203dedc1d8`.
- Contrôle #71 : workflow terminé avec succès.
- Variant exécuté : Debug. Tests unitaires : 1 193, 0 échec, 0 erreur, 0 ignoré. Tests instrumentés sur émulateur : 5, 0 échec, 0 erreur, 0 ignoré (4 tests OCR russe hors ligne et 1 test de rendu Dashboard Compose).
- Captures réelles Compose récupérées : `dashboard-preview.png` et `dashboard-shortcuts-preview.png`, 1080 × 1920 chacune. Inspection visuelle faite : en-tête/profil/Coach/mascotte et les huit raccourcis colorés sont rendus. La capture des raccourcis commence au milieu du défilement pour inclure les huit cartes et les actions de capture.
- Les quatre illustrations de loup saisonnières WebP ont été inspectées visuellement : loup seul, visage dégagé, sans casque. Les alias et ressources adaptatives sont présents. L'affichage réel par un launcher physique reste à tester.
- `.github/workflows/android-apk.yml` est actuellement un workflow de contrôles sans APK : `testReleaseUnitTest`, `lintRelease`, archivage des rapports. Il ne compile ni ne signe ni ne publie d'APK. Ne pas se fier aux anciennes sections qui décrivent une publication déjà configurée.
- Tests Release et lint Release : pas encore exécutés dans le contrôle #71. Secrets de signature : présence et validité non vérifiées. Aucun APK final n'est disponible.
- `main` est restée inchangée à `592b02bbe25cf575beaa6bb1983b6cbb95f3465a`.
- Les artefacts du contrôle #71 sont archivés dans GitHub Actions : `dashboard-compose-previews` et `android-test-diagnostics` (expiration prévue le 30/12/2026).

Avant APK final : terminer les audits fonctionnels et sécurité ouverts, réconcilier le workflow Release réel avec cette procédure, vérifier les secrets de signature, exécuter les tests/lint Release, puis construire et vérifier le seul APK final. Ne pas créer d'APK intermédiaire.

---

# Android — préparation de la validation finale et de l’APK Release

Branche de travail : `android/rebuild-from-main`  
Branche protégée par la procédure : `main` (ne pas modifier pendant les chantiers)  
Application : `com.landsofjail.assistant`  
Module Gradle : `:app` sous le dossier `android/`

## Règle de quota

- Ne pas déclencher les workflows Actions pendant les travaux ordinaires.
- Les workflows Android sont déclenchés manuellement uniquement.
- Garder une seule campagne finale de validation après fermeture des chantiers.
- Ne pas publier/remplacer l’APK de référence avant réussite des tests, de la compilation Release et de la vérification de signature.
- Ne pas supprimer les anciens artefacts avant validation du nouvel APK sur appareil.
- Campagne finale canonique : `.github/workflows/android-apk.yml` (`Compiler APK Android`), déclenchée manuellement sur `android/rebuild-from-main` ; elle exécute tests Release, lint, compilation Release signée et contrôles APK.
- `.github/workflows/nightly-android-checks.yml` est un contrôle/debug manuel distinct : son APK debug ne remplace jamais l’APK Release et ce workflow ne doit pas être lancé en plus pendant la campagne finale, sauf diagnostic ciblé.

## État technique constaté à la préparation

- 33 fichiers de tests unitaires présents dans `android/app/src/test` (inventaire après ajout des tests d'ownership).
- Aucun fichier sous `android/app/src/androidTest` : pas de suite instrumentée/emulateur actuellement configurée.
- Dépendances de test : JUnit 4.13.2 et Robolectric 4.14.1.
- Java cible : 17 ; Android compile/target SDK : 35 ; minimum SDK : 26.
- Gradle wrapper absent dans l’arborescence : les workflows installent Gradle 8.11.1 explicitement.
- Le modèle OCR russe est téléchargé pendant `preBuild`, puis contrôlé par taille et empreinte Git blob SHA-1.
- Firebase est facultatif à la compilation si `google-services.json` n’est pas présent.
- La signature Release dépend des quatre secrets GitHub : `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Leur disponibilité et leur validité ne peuvent être confirmées que par la campagne finale.
- Le workflow Release vérifie déjà la présence du keystore et de l’alias avant compilation ; un APK debug ne doit jamais être présenté comme mise à jour stable.

### Inventaire des 31 fichiers de tests présents

- `SeasonalLauncherIconTest`
- `CaptureInboxValueParserTest`
- `CaptureTempFileCleanupTest`
- `ScreenCaptureSourceCleanupTest`
- `BackupStorageCoordinatorTest`
- `CloudProfilePayloadValidatorTest`
- `CloudProfileBatchIdentityTest`
- `GiftCodeRepositoryTest`
- `LegacyProfileMigrationTest`
- `OnDeviceIdeaTranslatorTest`
- `PlayerProfileBackupArchiveTest`
- `ForticladCostCatalogTest`
- `ProgressionCatalogTest`
- `ProgressionCoachTest`
- `ProgressionPlayerProfileTest`
- `ResearchCatalogTest`
- `ResearchPlannerTest`
- `RobotRecordMergeTest`
- `SvSScoreCalculatorTest`
- `TroopTrainingCatalogTest`
- `OcrCategoryRoutingTest`
- `OcrLanguageRoutingTest`
- `OcrNumericParsingTest`
- `RobotPortraitMatcherTest`
- `ScreenRecognitionEngineTest`
- `AllianceVerificationTimestampTest`
- `CaptureAnalysisQueueStoreTest`
- `RoutineStateRecoveryTest`
- `ScreenshotBitmapDecoderTest`
- `UsageForegroundEventStateTest`
- `AlliancePushVisibilityTest`

### Couverture renforcée pendant la préparation

- `RoutineStateRecoveryTest` vérifie maintenant que les durées hors limites, les types JSON incorrects, les horodatages négatifs, les états pause/échéance contradictoires et les saisies de durée mal formées sont mis en quarantaine sans écraser la valeur d’origine.
- `PlayerProfileBackupArchiveTest` vérifie que l’export refuse un état de minuterie contradictoire ou une saisie invalide avant de toucher au fichier de destination.
- `PlayerProfileBackupArchiveTest` vérifie également le rejet des noms de profil vides/trop longs et des identifiants invalides avant toute modification du fichier de destination ; la même validation d’identité est appelée à l’import.
- Un scénario d’import modifie volontairement le manifeste et son SHA-256 pour injecter un identifiant invalide puis un nom vide ; chaque archive doit être refusée sans remplacer les profils déjà présents sur la tablette.
- Les cas de non-régression ZIP/profils sont ajoutés aux fichiers de tests existants. Le nouveau fichier `CloudProfileBatchIdentityTest` porte l’inventaire global à 31 fichiers. Les tests n’ont pas encore été exécutés.

### Couverture renforcée — migration du Coach historique

- La migration lit le format réel DataStore Preferences des anciennes versions et les deux clés de l'inventaire Forticlad séparé.
- Les tests Robolectric de `LegacyProfileMigrationTest` vérifient les données de progression, la priorité du profil actuel, le complément de stocks partiels, la conservation des sources et le rejet d'un JSON corrompu ou d'un identifiant dangereux.
- Le verrou global `legacy_profile_migration_blocked_v1` posé après une restauration ZIP bloque aussi la migration des anciens stores du terminal de destination ; un profil restauré garde la priorité et les données de l'appareil ne sont pas fusionnées. Les fichiers historiques ne sont pas supprimés. En cas d'échec du commit cible, la migration échoue sans effacer les sources ; le chargement du Coach reste bloqué plutôt que d'afficher un profil vide et d'autoriser un écrasement.
- Sept scénarios ajoutés au fichier existant ; l'inventaire reste à 31 fichiers de tests. Aucun test/build/Actions n'a été exécuté.

### Preuve de sauvegarde avant adoption d’un profil historique

- Le rapport d’export ZIP possède maintenant un constructeur interne : le code appelant ne peut pas fabriquer librement un rapport de sauvegarde prétendument vérifié.
- `PlayerProfileBackupArchive.verifyExportedArchive` relit le document SAF au moment où l’adoption est confirmée, applique la limite physique de 160 Mio et compare le SHA-256 complet aux octets validés lors de l’export.
- `fingerprintProfile` centralise la sérialisation canonique (`encodeDefaults=true`) utilisée pour l’empreinte du profil source ; l’export et le futur contrôle de fraîcheur doivent utiliser cette même fonction.
- Deux tests sont ajoutés : document intact puis modifié après export, et URI illisible / empreinte mal formée. Ils sont écrits mais non exécutés.
- Cette étape ne crée pas encore le dialogue d’adoption ni le commit atomique du marqueur de propriété : l’adoption explicite reste non disponible dans l’interface.

### Couverture renforcée — notifications d’alliance après déconnexion

- Le service FCM vérifie maintenant la permission de notification, la présence d’un corps de message et l’existence d’une session Supabase locale avant d’afficher une annonce.
- Une désinscription distante qui échoue ne suffit donc plus à afficher des notifications d’alliance sur un appareil dont l’utilisateur est déconnecté.
- `AlliancePushVisibilityTest` couvre les quatre combinaisons utiles : session absente, permission refusée, corps absent et parcours autorisé.
- Tests ajoutés, mais non exécutés.

- L'enregistrement d'un jeton FCM et la déconnexion sont maintenant sérialisés par un même mutex : une inscription déjà en cours doit finir avant la suppression distante, et une inscription qui attend la déconnexion ne peut pas réutiliser la session supprimée. Ce contrôle est statique ; le scénario réseau concurrent reste à valider avec un compte de test.
- Ordre de verrouillage constaté dans les parcours concernés : mutex FCM, puis mutex session lors de la déconnexion ; l'inscription FCM prend le mutex FCM puis appelle le renouvellement de session. Les changements de formatage de ces sections n'altèrent pas cet ordre. Le test manuel doit aussi vérifier qu'une inscription FCM en attente de déconnexion ne recrée pas la ligne du terminal après la suppression.

- Le parcours de déconnexion est également sérialisé avec le renouvellement du jeton de session. Sans ce verrou partagé, un renouvellement pouvait lire l'ancienne session juste avant la déconnexion, puis réécrire les nouveaux jetons après l'effacement local. Le test final devra provoquer simultanément un renouvellement et une déconnexion, puis vérifier que la session reste absente sur disque.
- Les opérations réseau de connexion et d'inscription partagent désormais ce même verrou jusqu'à la fin de l'enregistrement local. Une réponse de connexion arrivée après une déconnexion ne peut donc plus recréer la session. Le test final doit couvrir connexion/déconnexion et inscription/déconnexion simultanées ; aucun test concurrent déterministe n'est encore ajouté ni exécuté.
- Le chemin synchrone `readSession()` est désormais strictement en lecture seule : une préférence partielle, un payload corrompu ou une clé Keystore invalidée produit `null` sans effacer les valeurs. Cela supprime la course où `currentSession()` pouvait effacer une nouvelle session écrite en parallèle par `authenticate()`. Les valeurs illisibles sont remplacées par la prochaine authentification réussie ou effacées par une déconnexion sérialisée. Il reste à ajouter un test ciblé du comportement de lecture corrompue et à vérifier le parcours sur appareil ; aucun test n'a été exécuté.

### Contrôle Release / services Android (audit statique)
- Le workflow `.github/workflows/android-apk.yml` échoue explicitement si les quatre secrets de signature sont absents ; il ne publie pas d'APK debug en remplacement. Les tests Release et lint précèdent la compilation signée, puis la signature, l'alignement ZIP et le SHA-256 sont vérifiés.
- Le manifeste déclare `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION` et le sous-type spécial documenté pour le service de détection.
- Vérification statique uniquement : il reste à tester sur Android 14 et 15 les démarrages du service, les refus de permissions et la révocation MediaProjection ; aucune exécution sur appareil n'a été faite.

### Lacunes à traiter avant la campagne finale

- Ajouter des tests de panne/injection pour l’échec réel de `SharedPreferences.commit()` et une vraie reprise après mort du processus pendant une importation ZIP. Le nettoyage des images orphelines et des ZIP temporaires existe déjà ; `startupCleanupDeletesOnlyUnreferencedRestoredImages()`, `startupCleanupDoesNotDeleteImagesWhenProfileDataIsUnreadable()` et `startupCleanupPreservesImagesWhenProfilePreferenceHasWrongType()` couvrent les états laissés sur disque, mais pas encore le kill du processus au milieu de l'import ni l'échec injecté de `commit()`.
- Ajouter un test ciblé du lecteur de session : préférences partielles et payload/clé illisibles doivent retourner `null` sans effacer une session valide écrite en parallèle ; la lecture synchrone ne doit jamais muter le stockage.
- Ajouter un test de la fonction `send-alliance-push` vérifiant qu’un destinataire encore présent dans l’ancienne boîte de réception mais ayant quitté l’alliance ne reçoit plus de push. Le filtre des membres actifs est en place, mais la fonction n’a pas été déployée ni testée.
- Ajouter des tests Edge FCM : un jeton n'est supprimé que si la réponse Firebase contient explicitement `errorCode: UNREGISTERED` ; un HTTP 404 générique, une erreur de configuration ou une erreur d'envoi temporaire ne doit pas supprimer le jeton.
- Ajouter des tests de non-régression sur les parcours qui auront été modifiés dans les prochains lots ; ne pas recopier des tests qui couvrent déjà la même règle.
- Les autorisations Usage Access et MediaProjection, le comportement du service Android, les notifications, les overlays et l’installation/mise à jour exigent des essais sur appareil ; aucun `androidTest` n’existe actuellement.
- Le transfert téléphone → tablette et la restauration des images doivent être validés sur deux appareils physiques avec une archive réelle de sauvegarde.
- La restauration d'un profil cloud a déjà une protection dédiée : elle bloque si le stockage local est en erreur ou si la file de capture/analyse est active, conserve les autres profils, ne réattache que les images locales dont l'identifiant d'analyse correspond, invalide les autosaves en attente sous `BackupStorageCoordinator.withExclusive`, puis valide la préférence avec `commit()`. Le test final doit vérifier le scénario où un autosave est déjà en attente pendant la restauration, ainsi que l'échec du commit ; aucun test instrumenté de ce parcours Compose n'est encore présent.
- La restauration cloud n'importe pas les URI d'images envoyées par le serveur : elles sont vidées côté carte puis seules les URI locales reconnues sont réassociées. Les images absentes doivent rester absentes sans faire échouer le profil entier.
- Le build dépend d’un téléchargement réseau du modèle OCR russe épinglé et de la vérification de son empreinte ; le runner final doit avoir accès à GitHub raw.
- Les secrets de signature ne sont pas lisibles par l’audit ; seul le contrôle de pré-vol du workflow final pourra établir qu’ils sont présents et utilisables.

### Réconciliation historique — stockage de progression

- Le store historique `ProgressionProfileStore.kt` n'est pas repris tel quel : son identifiant non borné pouvait être incorporé dans un nom de fichier. La cible impose désormais `[A-Za-z0-9_-]{8,80}`.
- Une migration dédiée `ProgressionProfileMigration` lit le vrai DataStore Preferences historique `progression_profile_<id>.preferences_pb` (clé `profile_json`), l'ancien SharedPreferences `progression_profile_<id>` (clé `profile`) et le stock séparé `forticlad_inventory_<id>` (clés `forticlad_cores`, `advanced_cores`).
- Priorité : profil cible déjà présent, puis DataStore historique, puis ancien SharedPreferences. Les stocks Forticlad historiques ne complètent que les champs sans valeur confirmée ; ils ne remplacent pas une quantité actuelle confirmée.
- La validation du JSON et de l'identité est stricte. Un JSON corrompu ou associé à un autre profil interrompt la migration sans créer de profil vide. Les fichiers sources restent conservés ; seul le commit cible et son marqueur valident la migration. Un marqueur déjà posé empêche de réimporter de vieux stocks lors d'un chargement ultérieur.
- Le chargement du Coach est asynchrone ; l'édition et la fusion des captures de ressources restent bloquées tant que la migration n'a pas abouti.
- `LegacyProfileMigrationTest` contient maintenant cinq scénarios supplémentaires : DataStore réel + inventaire complet, priorité des données actuelles, JSON DataStore corrompu et conservé, repli sur ancien SharedPreferences avec stock partiel, et rejet d'un identifiant dangereux.
- Tests écrits, non exécutés. Restent à couvrir : échec réel de `SharedPreferences.commit()`, reprise après arrêt du processus, fixture de profil historique vide et essai de migration sur appareil avec sauvegarde préalable.

### Point de vigilance prioritaire — séparation invité / comptes Supabase

- Comparaison des branches : l'ancienne branche `audit/ameliorations-android` contient une politique de propriétaire local (`LocalProfileOwnershipPolicy`), une politique de migration sauvegardée et autorisée (`WorkspaceMigrationPolicy`), des espaces de stockage par propriétaire (`WorkspaceStorageNamespace`) et un verrou de transition (`WorkspaceTransitionState`). Son ancien parcours de synchronisation des profils de jeu vérifiait le propriétaire local, l'identité Supabase au début et pendant l'envoi, ainsi qu'une empreinte locale inchangée.
- Ces quatre composants et l'ancien parcours ne sont pas présents dans `android/rebuild-from-main`. Ils ne sont pas à recopier en bloc : ils appartiennent à l'ancien modèle `LocalGameAccountProfile`, alors que la branche active utilise `SavedPlayerProfile` et `player_profiles_v1`.
- Écart actif confirmé : `CloudPlayerProfileBackupCard` prend toute la liste `localProfiles` fournie par les paramètres et l'envoie avec la session Supabase courante. Dans le stockage local inspecté, aucun marqueur de propriétaire invité/compte n'est vérifié avant cet envoi. Le serveur stocke les lignes par `user_id`, mais cela ne prouve pas à quel compte les profils locaux étaient destinés avant connexion.
- Ne pas effectuer d'adoption automatique et ne pas poser un propriétaire à partir de la seule session courante : cela pourrait attribuer les données préexistantes au mauvais compte. Chantier prioritaire avant d'élargir la synchronisation multi-comptes : définir une adoption explicite avec sauvegarde vérifiée, une séparation des profils invités et comptes, puis bloquer les envois si le propriétaire ne correspond pas à la session.
- Tests manuels à ajouter à la campagne : données locales créées hors connexion puis connexion au compte A ; déconnexion puis compte B ; vérifier qu'aucune donnée de A n'est proposée/envoyée à B sans adoption explicite ; changement de compte pendant un envoi ; modifications locales pendant un envoi ; restauration sur un appareil vierge. Vérifier également que les données historiques restent récupérables en cas de refus ou d'échec.
- Statut : constat statique, pas de test d'appareil ni de migration exécutée. Aucun changement de données ou de schéma Supabase effectué.

## Campagne automatisée finale

À lancer uniquement quand tous les chantiers de code sont clos et relus :

1. Vérifier que le commit testé est exactement le HEAD de `android/rebuild-from-main`.
2. Installer Java 17, Android SDK 35, build-tools 35.0.0 et Gradle 8.11.1.
3. Exécuter `gradle testReleaseUnitTest --no-daemon --stacktrace` : toutes les classes sous `src/test`, y compris les tests Robolectric.
4. Exécuter `gradle lintRelease --no-daemon --stacktrace` et traiter les erreurs bloquantes.
5. Compiler uniquement après succès des contrôles : `gradle assembleRelease --no-daemon --stacktrace`.
6. Vérifier que l’APK existe et n’est pas vide.
7. Vérifier la signature avec `apksigner verify --verbose --print-certs`.
8. Vérifier l’alignement avec `zipalign -c -v 4`.
9. Relever package, versionName, versionCode et empreinte SHA-256 de l’APK.
10. Archiver l’APK, son empreinte, les rapports JUnit et les résultats de lint comme artefacts de cette campagne.
11. Ne pas supprimer les artefacts précédents avant validation manuelle du nouvel APK.

Le workflow Release doit rester `workflow_dispatch` uniquement et limité à cette branche. Aucune compilation ne doit être déclenchée par chaque commit.

## Vérifications manuelles sur appareils

Ces vérifications ne sont pas couvertes par les 31 fichiers de tests unitaires :

### Installation et mise à jour
- Installer l’APK Release signé par-dessus la version stable existante, sans désinstallation.
- Confirmer que Android accepte la mise à jour (même applicationId et même certificat).
- Vérifier que le versionCode est strictement supérieur à celui de la version déjà installée.
- Ouvrir l’application, fermer complètement puis relancer.

### Profils et persistance
- Vérifier la liste des profils, le profil actif et le changement de profil.
- Vérifier héros, robots, ressources, progression, Forticlad, Gorilla, espace Alliance et données de routine.
- Confirmer que les données d’un profil ne se mélangent pas avec celles d’un autre.
- Vérifier que la fermeture/redémarrage ne fait pas disparaître les données.

### Sauvegarde et transfert téléphone → tablette
- Exporter une archive ZIP depuis une copie de sauvegarde du téléphone.
- Vérifier que l’archive contient les profils, les données attendues, les analyses et les images référencées.
- Importer sur la tablette sans désinstaller l’application.
- Contrôler profils, profil actif, images, espace Alliance et routine.
- Garder le téléphone et sa copie d’origine intacts jusqu’à validation complète sur tablette.
- Ne pas considérer la synchronisation cloud actuelle comme substitut à l’archive complète.

### Captures et OCR
- Tester l’accès Usage Access accordé, refusé puis révoqué.
- Laisser le jeu au premier plan plusieurs minutes, passer au lanceur puis à une autre application : la détection et la notification du jeu doivent s’arrêter sans conserver l’ancien package. Revenir au jeu doit réactiver la détection.
- Tester l’autorisation MediaProjection, l’annulation et une capture valide.
- Pendant une capture, révoquer MediaProjection depuis l’indicateur de confidentialité Android : le service doit libérer immédiatement projection, écran virtuel et ImageReader, puis terminer proprement le flux sans attendre le délai de sécurité.
- Déclencher deux demandes de capture presque simultanées : une seule session doit être créée et une seule capture publiée.
- Arrêter la détection pendant une capture, puis vérifier l’absence de notification persistante, de barre flottante ou de ressource MediaProjection résiduelle.
- Tester le partage d’une image et de plusieurs images.
- Tester la reprise après fermeture avec éléments en attente.
- Vérifier que les URI invalides/corrompues sont mises en quarantaine sans effacer les entrées valides.
- Vérifier l’OCR local et distant, les langues prises en charge et l’annulation réseau.

### Écrans métier
- Parcourir tableau de bord, ressources, progression, héros, robots, Forticlad, SvS, Alliance et routine.
- Vérifier les actions principales et les états vides/erreurs.
- Vérifier affichage téléphone et tablette, portrait/paysage si pris en charge.

## Conditions de livraison

L’APK final n’est déclaré prêt que si :
- tous les tests automatisés passent ;
- lint ne présente aucune erreur bloquante non résolue ;
- la Release se compile ;
- la signature et l’alignement sont vérifiés ;
- le certificat correspond à la signature stable attendue ;
- le versionCode autorise une mise à jour de l’installation existante ;
- les contrôles manuels téléphone/tablette et restauration sont concluants.

En cas d’échec, conserver les rapports et l’APK stable précédent, corriger sur la branche de travail, puis relancer uniquement la campagne nécessaire. Ne jamais annoncer une validation appareil si elle n’a pas réellement été faite.


### Complément audit — identité stable pendant une sauvegarde cloud multi-profils

- Le défaut de fractionnement du lot est maintenant protégé par `CloudProfileBatchIdentity`. La carte sauvegarde d'abord son instantané local, capture ensuite l'identifiant du compte connecté et le transmet à chaque envoi de profil ainsi qu'à la lecture cloud finale.
- Chaque méthode renouvelle la session puis compare l'identifiant obtenu à celui du lot avant de construire la requête. Le corps REST (`user_id`) et l'en-tête Authorization proviennent du même objet `Session` immuable : un changement de compte après cette vérification ne peut pas faire basculer la requête déjà construite vers le nouveau compte.
- Si le compte change entre deux profils, l'envoi suivant échoue avant toute écriture sous le nouveau compte ; les profils déjà envoyés restent sous le compte initial et l'interface indique un lot partiel. Si le compte change avant la lecture finale, celle-ci échoue aussi au lieu d'afficher la liste du nouveau compte comme résultat du lot.
- Cette protection empêche le mélange de comptes, mais ne rend pas le lot atomique : une partie peut déjà être enregistrée sur le compte initial avant une déconnexion/changement de compte. Le comportement de reprise reste à valider.
- `CloudProfileBatchIdentityTest` couvre le même compte après renouvellement, le rejet d'un changement de compte et l'absence de compte initial. Trois tests ajoutés ; non exécutés.
- Tests d'intégration encore requis avec transport HTTP et stockage de session injectables : changement A→B avant le profil 2, déconnexion pendant le lot, panne après N profils, modification locale pendant l'envoi, et vérification que chaque requête émise associe toujours le même `user_id` au jeton Authorization correspondant.
- Statut : garde d'identité implémentée et tests unitaires du garde ajoutés ; intégration réseau non testée. La propriété invité/compte des profils locaux reste un chantier distinct et non résolu.

### Complément audit — testabilité du dépôt d'authentification Supabase

- L'inventaire des sources de tests ne contient aucune classe `SupabaseAuthRepositoryTest` ni test dédié aux opérations REST de sauvegarde/lecture cloud. Les 31 fichiers actuels couvrent d'autres composants ; les tests de concurrence d'authentification mentionnés plus haut restent donc à créer.
- `SupabaseAuthRepository` construit directement son `OkHttpClient` et lit directement les préférences Android dans son constructeur. Les réponses HTTP, erreurs réseau et changements d'identité pendant une requête ne disposent pas actuellement d'un point d'injection visible pour des tests déterministes.
- Avant d'ajouter les tests de lot cloud, prévoir une petite seam de test : client HTTP injectable (ou interface de transport étroite) et stockage de session isolable, avec les implémentations de production inchangées. Éviter de tester la concurrence par temporisations arbitraires ou en appelant le vrai backend.
- Couvrir ensuite : refresh/session concurrente avec signOut, authentification A/B pendant un lot, HTTP 401/400, panne réseau après N profils, erreur RLS, réponse malformée et absence de jeton. Les tests doivent vérifier les requêtes réellement émises (Authorization et user_id) et l'état final des préférences.
- Statut : lacune d'architecture de test constatée statiquement ; aucun refactoring, aucune dépendance ajoutée et aucun test exécuté.


### Complément audit — migration historique et propriété des données locales (lots DD–DE)

- Comparaison directe des quatre composants de `audit/ameliorations-android` : `LocalProfileOwnership.kt`, `WorkspaceMigrationPolicy.kt`, `WorkspaceStorageNamespace.kt`, `WorkspaceTransitionState.kt`, ainsi que leurs tests. Ils définissent un modèle cohérent de propriété invité/compte, de namespaces isolés, de migration planifiée et d'invalidation des opérations asynchrones. Ils ne sont pas présents dans `android/rebuild-from-main` et ne sont pas intégrés au stockage actuel `SavedPlayerProfile/player_profiles_v1`.
- Risque concret dans la branche active : `LegacyProfileMigration.migrateIfNeeded()` est appelé dans le chargement initial de `LandsOfJailApp`. Il fusionne automatiquement les préférences historiques de `lands_of_jail_account_v1` dans le premier profil actuel, sans marqueur de propriétaire, sauvegarde vérifiée ni confirmation d'adoption. La protection `legacy_profile_migration_blocked_v1` est lue par le migrateur, mais aucune écriture de cette clé n'a été trouvée dans le parcours de démarrage inspecté. Une restauration ZIP qui ne définit pas explicitement cette protection pourrait donc laisser la migration historique fusionner des données préexistantes au prochain lancement ; vérifier le chemin exact de pose du drapeau avant toute modification.
- Risque connexe : la migration `profile_cloud_alliance_migrated_v1` transfère `cloud_alliance_id` depuis `lands_of_jail_account_v1` (ou `restored_cloud_alliance_id`) vers le profil actif sans vérifier l'identité Supabase à laquelle ce lien appartenait. Ce n'est pas une preuve d'accès indu à lui seul, mais c'est une association locale non attribuée qui doit être contrôlée avant d'afficher ou d'utiliser le lien avec un autre compte.
- Ne pas importer les quatre classes historiques isolément : leur namespace de préférences ne correspond pas au modèle multi-profils actuel et la politique ne sait pas encore migrer tous les champs de `SavedPlayerProfile` (robots, forticlad, journaux Gorilla, événements, SvS, captures et routine). Une migration partielle créerait un faux sentiment d'isolation.
- Décision : conserver les données sources, ne pas auto-adopter, ne pas changer les schémas ni les fichiers de préférences avant un inventaire exhaustif. Concevoir une migration dédiée au modèle actuel : snapshot complet et fingerprinté, sauvegarde ZIP vérifiée, choix explicite invité/compte, marqueur d'origine, namespace cible non existant, copie atomique, relecture/validation puis conservation de la source jusqu'à validation utilisateur.
- Tests à ajouter : démarrage avec legacy non attribué (aucune fusion automatique), ZIP restore suivi d'un redémarrage (aucune fusion de l'ancien appareil), adoption explicite après backup, refus compte A vers B, lien cloud d'alliance d'un autre compte, profil cible déjà présent, arrêt/crash entre copie et validation, et reprise sans perte.
- Statut : lots DD–DE, audit statique et comparaison historique uniquement. Aucun code ni schéma modifié ; aucun test, build ou workflow exécuté.

### Restauration ZIP — isolation de l'identifiant cloud d'alliance de la tablette

- Le blocage de migration des profils locaux (legacy_profile_migration_blocked_v1) était déjà écrit dans la transaction ZIP, mais la migration cloud d'alliance est un mécanisme distinct (profile_cloud_alliance_migrated_v1).
- Risque confirmé : si l'archive source ne contient aucun identifiant d'alliance, la migration au prochain démarrage pouvait encore lire cloud_alliance_id dans les anciennes préférences globales de la tablette et l'attacher au profil restauré.
- Correction sur android/rebuild-from-main : l'import ZIP marque désormais la migration cloud comme terminée si le payload source ne contient pas d'identifiant. Si l'archive en contient un, la migration reste active et donne priorité à restored_cloud_alliance_id. L'état antérieur de ce marqueur est inclus dans le retour arrière en cas d'échec du commit.
- Non-régression ajoutée dans PlayerProfileBackupArchiveTest : une archive sans ID, importée sur une tablette qui possède un ancien ID global, ne doit pas adopter cet ID ; une archive avec ID doit conserver la migration de l'ID source.
- L'ancien ID de destination peut rester physiquement dans les préférences legacy, mais le marqueur empêche sa migration vers les profils restaurés. Il n'est ni supprimé ni réattribué pendant l'import.
- Statut : correction et tests écrits, non exécutés. À confirmer pendant la campagne Release finale ; aucun workflow Actions ni build n'a été lancé.


### Migration legacy après restauration ZIP — lot DG
- Ajout d'un test ciblé dans `LegacyProfileMigrationTest` : lorsque `legacy_profile_migration_blocked_v1` est actif après restauration ZIP, les anciennes préférences de la tablette (héros et espace alliance) ne sont pas fusionnées dans le profil restauré.
- Le test vérifie aussi que les préférences legacy de destination restent intactes : le mécanisme de blocage ne détruit pas la source locale.
- Ce test complète les tests d'import ZIP du marqueur cloud d'alliance ; il ne remplace pas un essai réel de redémarrage sur tablette.
- Test ajouté mais non exécuté. Aucun build, APK ou workflow Actions lancé.


### Lots DI–DJ — cohérence d'identité pendant une sauvegarde cloud multi-profils
- Relecture du code actif : `CloudPlayerProfileBackupCard` valide le lot complet, construit les JSON avant le premier envoi et sauvegarde localement le snapshot ; les profils sont ensuite envoyés séquentiellement par `syncGameAccountProfile()`.
- Écart confirmé : chaque appel individuel obtient sa session via `refreshSession()`, dont le mutex ne couvre que le renouvellement. Il est libéré avant la requête REST ; le lot complet n'est donc pas lié à une identité immuable. Un changement de compte entre deux profils peut répartir un seul lot entre deux utilisateurs. Le RLS par `user_id` protège chaque ligne mais ne garantit pas la cohérence du lot.
- Ne pas corriger par un simple contrôle `user_id` avant chaque envoi : il subsisterait une course entre le contrôle et la requête. La correction doit sérialiser l'opération multi-profils avec les opérations qui changent l'identité (connexion, déconnexion, remplacement/renouvellement de session) et utiliser une identité/session figée pour tout le lot, avec vérification avant/après les appels réseau. Définir un ordre unique des verrous pour éviter les interblocages.
- Prévoir une abstraction de transport HTTP et de stockage de session injectables avant les tests déterministes ; le dépôt instancie actuellement son client HTTP et son stockage Android directement.
- Tests à ajouter : A→B avant le premier envoi ; tentative de changement de compte pendant le profil 2/N ; déconnexion pendant le lot ; échec réseau au milieu puis reprise ; réponse RLS 401/403 ; session expirée ; garantir qu'aucune ligne du lot n'est écrite sous B si le lot a commencé sous A.
- État : risque confirmé par lecture statique ; correction architecturale et tests encore à faire. Aucun code applicatif, schéma SQL ou donnée Supabase modifié. Aucun test/build/Actions exécuté.


### Lots DK–DL — OCR multilingue et dépendance Tesseract russe
- Parcours vérifié : normalisation des codes de langue (suppression du suffixe régional), ML Kit Latin par défaut, moteurs ML Kit spécialisés ZH/JA/KO, ajout de Tesseract uniquement pour RU. Le parseur local conserve le texte brut et marque les catégories heuristiques comme nécessitant une confirmation visuelle ; ne pas présenter le score OCR comme une probabilité.
- Le modèle russe n'est pas commité dans le dépôt : c'est intentionnel. `android/app/build.gradle.kts` le télécharge pendant `preBuild` depuis une révision Tesseract `tessdata_fast` épinglée, vérifie taille + Git blob SHA-1 du modèle et du fichier de licence, puis l'inclut dans les assets APK. La dépendance Tesseract Android est déclarée. Aucun téléchargement runtime ni permission stockage externe nécessaire.
- Risque opérationnel de build identifié : le build dépend d'un accès réseau à GitHub raw au premier build/cache froid. Si la connexion est indisponible ou si l'hôte est bloqué, `preBuild` échoue avant compilation ; un build local déjà mis en cache peut masquer ce problème. Le workflow final doit donc tester un cache froid ou documenter clairement la dépendance réseau, sans retirer les vérifications d'intégrité.
- Contrôles finaux à effectuer : cache Gradle/tessdata froid, indisponibilité réseau simulée, téléchargement interrompu/reprise, modèle présent avec taille incorrecte, hash modèle incorrect, licence absente/hash incorrect, présence de `assets/tessdata/rus.traineddata` dans APK et reconnaissance russe hors-ligne sur appareil.
- Limite constatée : les tests unitaires couvrent la normalisation/routage et le classificateur, mais ne démontrent pas la qualité du modèle russe sur captures réelles. Prévoir un petit corpus de captures de jeu anonymisées par langue et appareil, avec valeurs attendues (puissance, ressources, noms) et taux d'incertitude ; aucune donnée de compte ne doit être intégrée au corpus.
- État : audit statique uniquement. Aucun modèle téléchargé, test Gradle, build ou workflow Actions lancé ; aucune modification du moteur OCR ou de la configuration Gradle dans ce lot.


### Lots DM–DN — cycle de vie du service de détection et révocation Usage Access
- Le service démarre en premier plan avec le type `specialUse` pour la surveillance UsageStats, puis passe au type `mediaProjection` uniquement pendant la capture ponctuelle autorisée. Le manifeste déclare les deux types et le sous-type `specialUse`. La capture reste déclenchée par une action utilisateur et le consentement système.
- La boucle vérifie périodiquement la permission Usage Access et s'arrête si elle a été révoquée. Le nettoyage `onDestroy()` annule la boucle, libère MediaProjection/VirtualDisplay/ImageReader, retire la fenêtre flottante et remet les états partagés à zéro.
- Course à couvrir : l'autorisation peut être révoquée après `hasUsageStatsPermission()` mais avant `UsageStatsManager.queryEvents()`. Une `SecurityException` dans le bloc IO peut terminer la coroutine de polling sans exécuter `stopMonitoringAndSelf()`, alors que le service peut rester en premier plan. Ajouter une gestion explicite de l'exception autour de la lecture UsageStats et un test ciblé via une abstraction injectable du lecteur ; ne pas assimiler une erreur de lecture à « jeu en arrière-plan ».
- Reprise après mort du processus : le service est `START_STICKY` pour la surveillance et redémarre avec intent nul, mais `START_NOT_STICKY` pour la capture ponctuelle seule. La capture n'est ajoutée à la file qu'après écriture JPEG privée et commit des URI ; au redémarrage, la file durable est la source de reprise. À tester en tuant le processus avant l'écriture JPEG, après écriture mais avant commit de file, après commit et avant publication UI, puis après staging dans la file d'analyse.
- Scénarios appareil/API 26, 33, 34 et 35 : autorisation Usage Access accordée/révoquée pendant polling, notification refusée, overlay refusé, arrêt via notification/barre flottante, swipe de l'application, processus tué par Android, redémarrage du service, projection révoquée pendant capture, écran verrouillé et retour depuis Paramètres. Vérifier absence de notification persistante orpheline, de fenêtre flottante détachée et de projection active après arrêt.
- FCM : `MainActivity.onResume()` relance la synchronisation du token si Firebase, permission notification et session sont disponibles ; `onNewToken()` déclenche également l'enregistrement. L'enregistrement réseau est asynchrone et non durable : valider qu'une ouverture ultérieure répare un enregistrement interrompu par la mort du processus.
- État : audit statique uniquement. Aucun changement de code, aucun test/build/Actions lancé. La gestion explicite de l'exception UsageStats reste une correction à effectuer avant la campagne finale.


### Correction — révocation Usage Access pendant queryEvents
- Le polling intercepte désormais explicitement `SecurityException` autour de l'appel IO à `getRecentForegroundPackage()`. Si Android retire l'accès entre le contrôle AppOps et `UsageStatsManager.queryEvents()`, le service affiche le message de révocation, appelle `stopMonitoringAndSelf()` et quitte la boucle.
- L'exception n'est pas convertie en `null` : elle ne peut donc pas être interprétée comme une transition normale vers l'arrière-plan, ni laisser l'ancien package actif.
- À valider en test : lecteur UsageStats qui lève `SecurityException` après un pré-contrôle positif ; vérifier arrêt du job, retrait de la notification et de la barre flottante, état partagé à faux. Compléter par un test appareil avec révocation depuis Paramètres pendant le polling.
- État : correction de code committée ; tests non exécutés, aucun build ni workflow Actions lancé.


### Cycle de vie des notifications de détection — nettoyage au teardown
- Le contrôle du service montre deux notifications distinctes : la notification persistante du service au premier plan et l'invite ponctuelle d'analyse. L'arrêt normal supprime déjà l'invite, mais `onDestroy()` ne la supprimait pas explicitement pour les autres chemins de destruction du service.
- `onDestroy()` annule maintenant aussi `NOTIF_ANALYZE_PROMPT_ID` après libération des ressources et remise à zéro de l'état. Cela évite qu'une invite d'analyse ancienne reste affichée après un teardown normal.
- Tests finaux : destruction pendant que l'invite est visible, arrêt depuis notification, arrêt depuis la barre flottante, puis vérifier absence de notification d'analyse résiduelle ; vérifier aussi que la notification FGS est retirée.
- Limite : Android ne garantit pas `onDestroy()` lors d'une suppression brutale du processus ; ce correctif ne prétend pas nettoyer une notification après un kill brutal.
- État : correction statique committée ; tests non exécutés.


### Précondition Release — empreinte du certificat stable
- Relecture du workflow `android-apk.yml` : il exige les quatre secrets de signature, décode le keystore, vérifie l'alias/mot de passe avec `keytool -list`, puis vérifie la signature cryptographique de l'APK avec `apksigner` et son alignement ZIP.
- Lacune restante : le workflow ne compare pas l'empreinte SHA-256 du certificat de l'APK à une empreinte stable connue provenant de l'APK actuellement installé ou du keystore de référence. Une autre clé valide configurée par erreur pourrait donc produire un APK cryptographiquement valide mais impossible à installer comme mise à jour.
- Avant le déclenchement Release final, relever l'empreinte SHA-256 du certificat de référence depuis une source de confiance (APK actuellement installé ou keystore validé), la faire confirmer, puis ajouter une comparaison stricte dans le workflow. Ne pas inventer ni déduire cette empreinte à partir du seul succès de `apksigner verify`.
- Statut : précondition de livraison identifiée, aucun secret ni workflow modifié. À résoudre avant la publication de l'APK final.


### Capture ponctuelle — erreurs de préparation et de persistance du frame
- Le chemin MediaProjection ne gérait pas explicitement les exceptions de `ImageReader.newInstance()`, `createVirtualDisplay()` ni celles du traitement asynchrone d'un frame (bitmap, JPEG, fichier privé, commit de la file). Une exception non interceptée sur le callback principal pouvait interrompre le processus au lieu de terminer proprement la capture ponctuelle.
- Correction : les échecs de création du lecteur/écran virtuel libèrent la projection, annulent le timeout, remettent l'état de capture à faux et reviennent au mode surveillance ou arrêtent le service selon son état initial. Les erreurs du callback de frame ferment l'image dans `finally`, affichent un message et passent par le nettoyage de fin de capture.
- Tests finaux à injecter : échec ImageReader, échec createVirtualDisplay, buffer/bitmap invalide, compression JPEG échouée, écriture/rename privée échouée, commit SharedPreferences échoué ; vérifier libération projection/display/reader, fermeture Image, absence de capture publiée si la file n'est pas durable, retour à l'état initial.
- État : correction statique committée ; tests non exécutés, aucun build/Actions.


### Notifications d'alliance — contrat FCM data-only vérifié
- Vérification croisée du client Android et de `supabase/functions/send-alliance-push/index.ts` : le serveur envoie actuellement un message FCM avec `message.data` uniquement (titre, corps, catégorie, identifiant et écran), sans bloc `message.notification`. Le callback `FcmMessagingService.onMessageReceived()` peut donc appliquer le contrôle local de session Supabase, permission de notification et corps non vide avant l'affichage, y compris lorsque l'application est en arrière-plan.
- Le risque de contournement par affichage automatique d'un payload FCM `notification` n'est pas présent dans le payload serveur actuel. Ne pas ajouter de bloc `notification` dans le futur sans revoir ce contrôle : Android peut afficher directement ce type de message en arrière-plan sans passer par la logique de visibilité de l'application.
- Tests à ajouter à la campagne : payload serveur strictement data-only ; application au premier plan et en arrière-plan ; session présente/absente ; permission accordée/refusée ; message sans corps ; vérifier qu'aucune notification n'est affichée après déconnexion. Vérifier également qu'une modification future du format FCM ne réintroduit pas le bloc `notification`.
- Limite : la vérification est statique sur le code actuel ; aucun message FCM réel, test Edge, test Android, déploiement ou build n'a été exécuté. Aucun défaut de payload constaté, donc aucun changement de code applicatif dans ce lot.


### Capture ponctuelle — nettoyage du JPEG si le commit de la file échoue
- Un audit du callback de frame a identifié un cas de fuite : le JPEG privé était créé avant le commit SharedPreferences de la boîte de réception. Si ce commit échouait, le flux se terminait correctement mais le fichier JPEG final restait orphelin (le nettoyeur existant ne supprime que les fichiers temporaires `.tmp`).
- Correction : mémoriser l'URI du JPEG dès sa création ; si une exception survient avant le commit durable de la boîte de réception, supprimer uniquement ce fichier source appartenant au dossier privé de captures. Dès que le commit réussit, conserver le JPEG même si la publication de l'état UI échoue : la boîte de réception persistée reste alors la source de reprise après redémarrage.
- Tests à ajouter : échec compression/écriture avant URI (aucun fichier final), commit de boîte de réception refusé (JPEG supprimé), commit réussi puis échec de publication UI (JPEG conservé et URI toujours présente dans l'inbox), succès complet (JPEG conservé jusqu'au staging durable). Vérifier que la suppression n'accepte jamais une URI hors du dossier privé `captures`.
- État : correction de code committée ; tests non exécutés, aucun build ni workflow Actions lancé.



### Partage Android de captures — borne de taille du lot entrant
- Relecture de `MainActivity.handleShareIntent()` et de `LandsOfJailApp.enqueueUrisSequentially()` : l'activité exportée accepte `ACTION_SEND_MULTIPLE`, fusionne et déduplique les URI, puis la file copie chaque source dans le stockage privé avec une limite individuelle de 32 Mio.
- La copie individuelle est bornée, mais aucun plafond global explicite n'est appliqué au nombre d'URI d'un intent partagé ni à la taille totale du lot avant la création de la liste, la copie séquentielle et la sérialisation de la file SharedPreferences. Un intent contenant un très grand nombre d'URI peut donc provoquer une consommation excessive de mémoire, de temps et d'espace privé, même si chaque fichier respecte la limite individuelle.
- Mesure à implémenter avant livraison : définir une limite explicite et documentée par lot et par file, dédupliquer avant admission, refuser le lot entier au-delà de la limite sans remplacer l'inbox existante, et conserver les URI refusées accessibles à l'utilisateur autant que le système le permet. Ne pas tronquer silencieusement le lot : cela ferait perdre des captures sans signal clair.
- Tests à ajouter : lot vide, lot à la limite, limite + 1, doublons, intent SEND simple, SEND_MULTIPLE volumineux, file déjà presque pleine, commit SharedPreferences refusé, reprise après redémarrage ; vérifier qu'aucune URI déjà durable n'est supprimée et qu'aucune copie partielle ne reste orpheline.
- État : risque statique confirmé ; aucun code modifié, aucun test/build/Actions lancé. Ce contrôle est distinct de la limite de 32 Mio par image et des audits de la file MediaProjection.


### Codes cadeaux — limitation des réponses HTTP des sources communautaires
- L'actualisation interroge jusqu'à huit catalogues en parallèle. Le téléchargement utilisait `readText()` sans limite de taille : une page anormalement volumineuse pouvait consommer une quantité de mémoire disproportionnée, multipliée par les téléchargements simultanés.
- Correction : lecture UTF-8 en flux avec plafond strict de 4 Mio par source, contrôle avant chaque écriture dans le tampon et fermeture du flux dans tous les cas. Une réponse trop volumineuse devient une erreur de source ; les autres catalogues peuvent continuer et le mécanisme existant conserve le snapshot précédent si toutes les sources échouent.
- Tests ajoutés : contenu exactement à la limite accepté, dépassement refusé, limite non positive refusée.
- État : code et tests ajoutés ; tests non exécutés. Aucun build ni workflow Actions lancé. Le plafond est par source ; avec huit téléchargements simultanés, la mémoire tampon de réponses est bornée à environ 32 Mio, hors overhead.


### Bloqueur P0 — ownership local avant synchronisation cloud

L'audit du parcours actif confirme que le garde d'identité de session du lot cloud ne suffit pas : `CloudPlayerProfileBackupCard` envoie encore toute la liste locale à la session courante sans vérifier le propriétaire local de chaque profil. La migration legacy est appelée au chargement initial sans attribution explicite. Le marqueur `legacy_profile_migration_blocked_v1` est bien posé dans la transaction d'import ZIP et restauré lors du rollback ; il ne remplace pas un ownership général. Ne pas adopter automatiquement les profils legacy/ZIP. Avant validation finale, implémenter une adoption explicite et réversible avec backup ZIP vérifié + empreinte, isolation invité/compte, validation du propriétaire et de la session avant chaque écriture, puis ajouter les sept scénarios listés dans `HISTORICAL_BRANCH_RECONCILIATION.md` (lot D). Aucune de ces validations n'est considérée comme passée.


### Ownership des profils locaux — garde-fou avant validation cloud

- Un registre local persistant `player_profile_ownership_v1` est ajouté. Les profils historiques sans marqueur restent `UnclaimedLegacy`, les nouveaux profils sont marqués `Guest`, et un registre corrompu échoue en mode fermé.
- La création d'un profil invité n'est autorisée qu'après commit du marqueur local. Le commit des préférences est contrôlé.
- La sauvegarde cloud refuse désormais tout le lot avant le premier envoi si chaque profil n'est pas attribué explicitement au même UUID que la session Supabase courante. Aucun profil historique ou invité n'est adopté implicitement.
- `ProfileOwnershipRegistryTest` contient 12 scénarios de politique (adoption, compte correspondant, séparation invité/compte, empreinte et données invalides). `ProfileOwnershipStoreTest` ajoute 7 tests Robolectric : persistance, profil historique non réclamé, type de préférence corrompu, séparation des comptes, attribution après restauration cloud, changement de compte et refus de réattribuer un profil déjà détenu. Ils ne sont pas exécutés.
- Bloquants restants : interface d'adoption explicite avec export ZIP vérifié et empreinte de snapshot ; persistance atomique de l'attribution après restauration cloud ; tests Robolectric de stockage/corruption/commit ; tests d'intégration de changement de compte pendant un lot.


- La restauration d'un profil cloud conserve l'identifiant du compte authentifié au moment de la lecture RLS. Le callback compare cet identifiant au compte courant et refuse si la session a changé.
- Le profil restauré et son marqueur de propriétaire sont maintenant enregistrés dans le même commit SharedPreferences, sous le verrou exclusif de sauvegarde. Un profil appartenant déjà à un autre compte est refusé.
- Trois nouveaux tests Robolectric ont été ajoutés pour ces règles ; ils ne sont pas exécutés.

- `PlayerProfileBackupArchiveTest` ajoute `exportAndImportPreservesPausedCustomizedRoutineTimer` : le round-trip conserve une routine personnalisée activée en pause, sa durée, le temps restant et l'absence d'échéance active. Test écrit mais non exécuté.


### OCR local des fiches robots — écart historique confirmé
- Le test historique `RobotOcrBoundaryTest.kt` contient 31 scénarios de lecture de rareté/niveau/puissance, bonus, compétences, langues, alias et surtout de non-fuite entre cartes robots et panneaux bâtiments.
- Dans la cible, `LandsOfJailOcrParser.parseLocalOcrText` ne retourne que puissance, ressources, héros et éléments incertains ; `LocalOcrExtraction` ne possède pas de liste de robots. Le classificateur « robots » et la fusion `RobotRecord` ne constituent pas une extraction de fiches OCR.
- Décision : ne pas porter l'ancien parseur tel quel (modèle incompatible), mais ajouter un extracteur de fiches robots au contrat local actuel si l'extraction hors ligne des robots est requise. Priorité aux limites de carte et à l'absence de fuite vers la fiche suivante/les bâtiments, puis aux champs et langues. Les 31 cas historiques sont à réécrire contre `RobotRecord`.
- État : écart statique confirmé ; aucun code modifié, aucun test/build/Actions exécuté.


### OCR russe — niveaux abrégés des bâtiments
- Les quatre tests historiques de `RussianBuildingAbbreviationOcrTest` couvrent 12 bâtiments et le niveau du Bureau du directeur/QG, avec le marqueur cyrillique `Ур.`.
- Le parseur cible ne retourne pas de niveaux individuels de bâtiments dans `LocalOcrExtraction`; le regex QG actuel ne reconnaît pas « Офис начальника » ni `Ур.`. Le classificateur de catégorie et le moteur Tesseract russe ne prouvent pas l'extraction de ces niveaux.
- À implémenter/réécrire : parsing russe des libellés + abréviation, séparation QG/bâtiments, fixtures anti-confusion sur 12 cas. Aucun test exécuté.


### Rapprochement OCR historique — snapshots robots et parseur complet
- `RobotProfileSnapshotTest` (5 tests) vérifie isolation par profil, sérialisation, ID, provenance, incertitude par champ, horodatage et recherche d'alias. Le `RobotRecord` cible ne contient pas ID/source/incertitude par champ/horodatage ; les tests de fusion ne prouvent pas ces invariants. Décision produit requise avant d'étendre le modèle.
- `LandsOfJailOcrParserTest` historique compte 188 tests. La cible a scindé les tests par domaine, mais son parseur local actuel ne prend pas de géométrie OCR, ne retourne pas de niveaux de bâtiments ni de fiches robots. Les 188 scénarios ne sont pas déclarés migrés sur la base de simples suites de routage/nombres.
- Préparer une matrice de portage assertion par assertion, avec priorité aux non-inventions, aux limites entre panneaux/cartes, aux associations par coordonnées, aux langues et à la séparation HUD/ressources/puissance. Aucun test exécuté.


### Adoption explicite — contrat technique après audit de l'archive ZIP

Relecture du code actif (PlayerProfileBackupArchive.kt, ProfileOwnershipRegistry.kt, ProfileOwnershipStore.kt) :

- L'export est déjà exécuté sous BackupStorageCoordinator.withExclusive. Il capture les préférences en snapshot, encode profiles.json, calcule les SHA-256 de chaque entrée, construit le ZIP, puis relit le document SAF et compare le SHA-256 de l'archive relue à celui de l'archive préparée. Un export n'est donc pas déclaré réussi si le fournisseur SAF ne restitue pas les mêmes octets.
- Cette vérification prouve l'intégrité de l'archive écrite, mais le Report public ne retourne ni l'identifiant du profil exporté ni son empreinte de snapshot. Le ZIP exporte la collection complète de profils ; il ne constitue pas encore une preuve typée attachée à un profil donné.
- ProfileOwnershipRegistry.fingerprint(snapshot) fournit SHA-256 d'une chaîne, et adoptLegacyProfile(...) exige déjà backup vérifié, confirmation explicite et égalité entre empreinte actuelle et empreinte approuvée. Mais aucun parcours UI ne construit aujourd'hui une preuve issue du ZIP puis ne la consomme sous verrou.
- Le stockage de l'ownership peut écrire le registre dans le même SharedPreferences.Editor que les données du profil. Cela donne le mécanisme de commit atomique local nécessaire, mais il faut relire le registre et le profil dans la section exclusive au moment de l'adoption.

**Contrat à implémenter avant d'activer l'adoption :**
1. Sous verrou exclusif, capturer le profil ciblé et calculer une empreinte canonique déterministe de ses données réellement exportées (pas du nom affiché ni d'un objet mutable).
2. Exporter le ZIP et exiger le succès de la relecture SAF déjà présente. Produire une preuve interne liée à l'ID du profil, à l'empreinte capturée et au digest de l'archive effectivement relue ; ne jamais accepter un simple booléen UI « sauvegarde faite ».
3. À la confirmation utilisateur, reprendre le verrou, relire la session authentifiée, le registre d'ownership et le snapshot courant ; refuser si la session, l'owner ou l'empreinte a changé, si le registre est corrompu, ou si la preuve ne correspond pas au profil.
4. Appeler la politique adoptLegacyProfile avec la confirmation explicite, puis enregistrer le marqueur et toutes données concernées dans un seul commit contrôlé. En cas d'échec, ne pas annoncer l'adoption.
5. Invalider les autosaves en attente autour de la transaction et tester les courses autosave/adoption, changement de compte, modification du profil après export, archive modifiée, échec de lecture SAF, commit SharedPreferences refusé et double confirmation.

**Décision de sécurité :** ne pas brancher directement le booléen backupVerified sur le résultat d'un picker ou sur l'ouverture d'un URI. La preuve doit provenir du chemin d'export vérifié et rester liée au profil et au snapshot exacts. Aucun changement de code dans ce lot ; tests/build/Actions non exécutés.



### Première brique implémentée — preuve d'export ZIP par profil

- `PlayerProfileBackupArchive.Report` retourne maintenant le SHA-256 de l'archive exactement relue depuis le fournisseur SAF après écriture, ainsi qu'une empreinte SHA-256 par profil capturée depuis le snapshot local avant réécriture des URI d'images.
- La table des empreintes de profils est intégrée au manifeste ZIP ; le digest retourné lie donc les octets du manifeste et de `profiles.json` à la preuve d'export.
- Un test vérifie le format du digest, la présence de chaque ID de profil et l'égalité des empreintes avec les snapshots source attendus.
- Correctif de portée appliqué : le digest vérifié est conservé après le nettoyage du fichier ZIP temporaire avant construction du rapport.
- Limite : la preuve n'est pas encore consommée par une interface d'adoption. La confirmation doit revalider le digest du document SAF et relire le profil/session/ownership sous verrou avant commit. Le champ du manifeste n'est pas un substitut à ces contrôles.
- État : code et assertions ajoutés ; tests non exécutés. Aucun build/APK/Actions lancé.


### Adoption explicite — transaction de vérification ajoutée (lot U)

- Nouveau service `ProfileOwnershipAdoption.adoptAfterVerifiedBackup` : exécute la transaction sous `BackupStorageCoordinator.withExclusive`.
- La session est relue via le fournisseur injecté à l'intérieur du verrou ; la fonction ne peut donc pas réutiliser un identifiant de session capturé avant une attente.
- Le document SAF est relu et son SHA-256 comparé au digest de l'export ; le profil courant est ensuite relu depuis les préférences et son empreinte canonique comparée à celle approuvée lors de l'export.
- Le registre d'ownership est relu sous verrou ; seuls les profils legacy/guest peuvent être adoptés, et le marqueur d'appartenance est écrit par commit durable.
- Confirmation absente, session indisponible, archive altérée, profil absent/modifié, registre invalide ou commit refusé bloquent l'adoption. L'ancien marqueur reste intact si le commit échoue.
- Tests Robolectric écrits pour adoption réussie, archive modifiée, snapshot modifié, confirmation absente et session absente.
- **Limite restante :** le service transactionnel et ses tests sont ajoutés, mais le parcours Compose qui lie le bouton d'export, le rapport obtenu et la boîte de confirmation n'est pas encore branché. Ne pas présenter l'adoption comme disponible dans l'interface.
- État : code/tests écrits ; non exécutés. Aucun build, APK ou workflow Actions lancé.


### Forticlad — normalisation pure et tests de bornes (lot V)

- Extraction de `normalizeForticladBuildingProgress` dans le modèle : niveau 0–10, étapes terminées 0–4, cible strictement supérieure au niveau courant et plafonnée à 10 ; niveau 10 conserve cible 10.
- `ResourcesScreen` utilise désormais cette fonction unique pour normaliser les données avant calcul du coût, au lieu de dupliquer les règles dans le composable.
- Tests unitaires écrits pour données valides, valeurs négatives/excessives, cible invalide et niveau maximal.
- État : tests écrits, non exécutés. Aucun build/APK/Actions lancé.


### Adoption legacy — raccordement Compose (lot W)

- Le menu Sauvegarde propose désormais « Préparer l’adoption du profil actif ».
- Ce parcours crée un ZIP avec le picker SAF existant, conserve l'URI et le rapport de vérification, puis affiche une confirmation explicite indiquant le compte connecté comme cible.
- La confirmation appelle `ProfileOwnershipAdoption` ; la session est relue au moment de la transaction, et l'archive ainsi que le snapshot du profil sont revérifiés sous verrou.
- Annulation du picker, état d'analyse en cours, export concurrent et changements de snapshot sont traités sans attribuer le profil.
- Les autosaves sont temporairement suspendus et invalidés pendant l'adoption, puis l'état précédent est restauré.
- Succès : le marqueur local autorise la synchronisation du profil avec le compte ; cela ne signifie pas que les données ont déjà été envoyées au cloud. La sauvegarde ZIP reste conservée par l'utilisateur.
- État : raccordement source effectué ; tests UI et tests automatiques non exécutés. Aucun build/APK/Actions lancé.


### OCR — anti-confusion puissance / ressources / éliminations (lot X)

- Le fallback OCR qui infère une puissance depuis un nombre compact isolé est désormais bloqué si une ressource nommée a déjà été extraite ou si le texte contient un libellé de compteur d'éliminations dans les langues prises en charge par ce garde-fou.
- Une puissance explicitement libellée reste prioritaire et exploitable même lorsque ressources et éliminations sont présentes.
- Un nombre HUD isolé sans autre contexte reste conservé comme observation incertaine, pas comme valeur confirmée.
- Quatre tests de régression ajoutés : ressource nommée, contexte éliminations, puissance explicite avec compteurs voisins, nombre isolé incertain.
- Limite : la géométrie des boîtes OCR et l'association spatiale des cartes ne sont pas restaurées dans l'API actuelle ; les tests historiques de positionnement restent des écarts ouverts.
- Tests non exécutés ; aucun build/APK/Actions lancé.


### OCR russe — puissance et niveau du QG (lot Y)

- Ajout du libellé russe `Мощь` à la reconnaissance explicite de puissance.
- Ajout de `Офис начальника` et de l'abréviation `Ур.` pour le niveau du QG, que le niveau soit avant ou après le nom.
- Trois tests de régression ajoutés : les deux ordres d'affichage et la non-attribution du niveau de la cuisine au QG.
- Limite : les niveaux des autres bâtiments ne sont pas représentables dans `LocalOcrExtraction` ; aucun niveau de bâtiment générique n'est inventé.
- Tests non exécutés ; pas de build/APK/Actions.


### Lot Z — adoption : sérialisation avec les changements de session

La revue statique du parcours Compose a identifié une course que le simple appel à `currentSession()` sous `BackupStorageCoordinator` ne fermait pas : le verrou des données locales n'est pas le verrou utilisé par sign-in/refresh/sign-out. Une déconnexion ou un changement de compte pouvait donc théoriquement intervenir après la lecture de l'identité et avant l'écriture du marqueur d'appartenance.

Correctif source ajouté : `SupabaseAuthRepository.withSessionLock` maintient le même `sessionRefreshMutex` que l'authentification pendant toute la transaction d'adoption ; l'action relit la session sous ce verrou et conserve ensuite le verrou de stockage pour revérifier ZIP/profil et committer le marqueur. L'ordre est session → stockage ; aucun appel réseau n'est effectué dans cette section. Le helper libère le mutex dans `finally`, y compris si la coroutine est annulée.

À vérifier en campagne finale : compilation Kotlin, absence de deadlock avec restauration/import, sign-out et refresh concurrents, annulation coroutine, compte A→B pendant le picker, et échec de commit. Aucun test ni build exécuté dans ce lot.


### Lot AB — campagne OCR multilingue

Ajouter à la validation finale les captures de ressources en russe, espagnol et italien, avec quantités entières, séparateurs locaux, alias doublons et présence simultanée d'une puissance explicitement libellée. Vérifier que les libellés alternatifs d'une même ressource ne créent pas plusieurs entrées et qu'aucune quantité n'est promue en puissance. Le test unitaire source a été ajouté mais n'a pas été exécuté ; les captures réelles restent nécessaires pour valider la qualité OCR en appareil.


### Lot AD — turc et fixture allemand

- Le parseur de ressources ajoute les libellés turcs Yiyecek, Odun, Çelik, Benzin, Elmas et Altın.
- Test unitaire des six catégories turques et de l'absence de puissance inférée.
- Correction du fixture allemand : les séparateurs étaient des caractères `\\n` littéraux et non des retours à la ligne, ce qui ne testait pas six lignes indépendantes.
- Tests non exécutés ; les captures réelles turques restent à ajouter à la campagne appareil.


### Lot AE — statut des langues, sélecteur versus OCR

- Le sélecteur `AppLanguage` expose actuellement six langues : FR, TR, RU, ZH, DE et EN.
- ES/IT ont des alias de ressources OCR, mais pas d'entrée dans le sélecteur.
- JA/KO disposent d'un routage vers les moteurs ML Kit spécialisés, mais ne sont pas proposés dans le sélecteur.
- TR est déjà une langue d'interface ; le lot AD complète ses libellés de ressources OCR.
- La présence dans le sélecteur ou du moteur OCR ne prouve pas une traduction intégrale ni une reconnaissance fiable de tous les écrans. La campagne finale doit mesurer ces dimensions séparément.


## Validation finale — nouveau tableau de bord Android

- [ ] Compiler l'écran et exécuter `DashboardLayoutTest`.
- [ ] Tester les neuf raccourcis et les quatre cartes de synthèse : chaque navigation doit ouvrir le bon onglet.
- [ ] Vérifier le profil actif affiché après changement/création/restauration de profil.
- [ ] Vérifier le sélecteur de langue et les libellés des raccourcis dans FR/EN/DE/TR/RU/ZH.
- [ ] Vérifier dernière capture, ouverture de l'historique, import image, capture manuelle, permissions, démarrage/arrêt de détection et filtre de package après le déplacement de la carte capture.
- [ ] Vérifier l'écran sur téléphone compact, téléphone large, tablette à partir de 720 dp, portrait et paysage ; confirmer le centrage et la largeur maximale.
- [ ] Vérifier que Paramètres, Idées, Codes, Préparation SvS, Objectifs et Journal événements restent accessibles.
- [ ] Recette appareil réelle et captures de référence avant de déclarer le tableau de bord validé.


## Campagne finale — Alliance et roster

- [ ] Exécuter `AllianceUiPermissionsTest`, `AllianceAnnouncementSecurityTest`, `AllianceProfileSyncWiringTest` et `AllianceMembershipRecoveryTest`.
- [ ] Vérifier connexion/déconnexion et changement de compte pendant que l’écran Alliance est ouvert : aucun roster ou message du compte précédent ne doit rester affiché ; récupérer ensuite les adhésions cloud et lier l’adhésion existante.
- [ ] Tester création d’alliance, invitation, acceptation d’un code et demande d’adhésion par serveur/tag ; suivre pending, approved et rejected.
- [ ] Après approbation, vérifier que l’adhésion apparaît et que le bouton de liaison ouvre le bon roster.
- [ ] Vérifier que le profil actif se synchronise vers `player_profiles`, que héros/robots/puissance sont visibles selon les droits RLS et que les données de troupes préexistantes ne sont pas écrasées.
- [ ] Matrice des rôles : R1–R3 sans commandes officier ; R4 publication/invitations/demandes ; R5 gestion des rangs, transfert R5, épinglage et suppression ; développeur R4 selon autorisation serveur.
- [ ] Vérifier boîte de notifications personnelle, marquage comme lu, broadcast durable, push, membres ayant quitté l’alliance et suppression d’une annonce sans effacement indu des notifications déjà reçues.
- [ ] Vérifier les profils visibles et les placeholders selon les règles RLS R1–R5.
- [ ] Ne déclarer le point Alliance entièrement fermé qu’après décision et migration serveur pour unicité d’adhésion, sortie/exclusion, parité du socle de migrations et RLS de `private.app_developers`.


## Réconciliation historique — nouveaux tests à exécuter en campagne finale

- [ ] `OcrImagePreprocessorRegressionTest` (Robolectric) : vérifier la conservation du bord pâle du badge et l'exclusion du fond bleu.
- [ ] `RussianTessdataAssetInstrumentedTest` (appareil/émulateur) : vérifier l'asset épinglé, la reconnaissance cyrillique locale et l'extraction des six catégories de ressources russes.
- [ ] Compiler les sources `androidTest` et vérifier la configuration `AndroidJUnitRunner` ; aucune exécution n'a été faite pendant la réconciliation.
- [ ] Adapter ou classer sans port direct les anciens tests CaptureRestore, MainActivitySmoke et ResourceNestedLists selon les API et l'interface actuelles.
- [ ] Décider du port du résolveur MANUAL/AUTOMATIC/MIXED, de l'historique idempotent et de la machine d'état Workspace avant de déclarer l'ancienne couverture fonctionnelle réconciliée.


### Lots AF–AG — calculateur et historique idempotent

- [ ] CalculatorDataResolverTest : 10 scénarios MANUAL/AUTOMATIC/MIXED, priorité manuelle, captures incertaines, conflits d'horodatage, libération d'override et isolation des clés de profils.
- [ ] IdempotentHistoryTest : 6 scénarios de remplacement/déduplication par ID, insertion en tête, limite, identifiant vide et limite invalide.
- [ ] Vérifier sur appareil qu'une capture rejouée ne crée pas de doublon dans l'historique et que les images locales restent associées au bon ID.
- [ ] Workspace : tests d'intégration de changement de compte, écran masqué pendant transition, invalidation des autosaves/leases, échec de chargement et reprise après déconnexion. Ne pas considérer le simple port d'une machine d'état pure comme preuve d'isolation.


### Lot AH — isolation de profil à valider

- [ ] Changer de profil pendant qu'un autosave est en attente : vérifier qu'aucun contenu n'est écrit sous le mauvais `active_profile_id`.
- [ ] Créer un profil neuf après avoir rempli Alliance, journal d'événements, SvS, objectifs et langue : vérifier que tous les champs sont vierges/valeurs par défaut.
- [ ] Redémarrer l'application après chaque changement et vérifier la persistance de l'ancien et du nouveau profil.
- [ ] Rejouer ces scénarios pendant import ZIP et pendant une synchronisation cloud, avec vérification des générations et de l'identité de session.
- [ ] Auditer séparément les préférences globales restantes (routines hors-jeu, cache gift codes, paramètres d'interface et permissions Android) avant toute migration vers un namespace par compte.


### Lot AI — périmètre des préférences globales

- [ ] Confirmer que la routine hors-jeu est volontairement partagée entre profils, ou définir la règle de cloisonnement avant migration. Vérifier que l'export/import ZIP conserve l'unique routine globale tant que ce choix n'est pas tranché.
- [ ] Vérifier que le cache cadeaux et les paramètres d'interface restent globaux et ne sont jamais présentés comme données synchronisées par profil.
- [ ] Confirmer l'absence de tracker de développement actif avant de classer définitivement les anciens fichiers correspondants comme non retenus.
- [ ] Tester un changement de compte Supabase sans modifier les préférences Android/globales ; vérifier séparément que les données joueur restent attachées au profil local et à son propriétaire.

### Vérifications supplémentaires — restauration cloud et changement de session

- Lancer en concurrence une restauration cloud et un sign-out : le sign-out doit attendre le commit ou le refus de restauration ; aucun profil ne doit être attribué à l’ancien compte après déconnexion.
- Lancer une restauration cloud et une authentification sur un autre compte : l’ordre session → stockage doit empêcher un changement d’identité au milieu du commit.
- Vérifier le refus d’un profil dont le propriétaire cloud diffère de la session verrouillée.
- Injecter un échec du commit SharedPreferences : le payload et le marqueur d’ownership doivent rester atomiques.
- Annuler la coroutine avant l’entrée dans la section critique et pendant l’attente du verrou ; aucun verrou ne doit rester bloqué.
- Vérifier l’absence d’interblocage avec autosave, import ZIP et adoption explicite (ordre de verrouillage session → stockage).

### Vérifications Workspace / ownership multi-compte

- Vérifier le contrat produit actuel : les profils sont des espaces locaux multi-profils indépendants de la session ; un compte différent ne peut pas synchroniser un profil possédé par un autre compte.
- Tester qu'un profil invité/legacy non adopté ne peut pas être envoyé au cloud.
- Tester qu'un profil appartenant au compte A ne peut être ni envoyé ni restauré par le compte B.
- Tester qu'un lot d'envoi multi-profils s'arrête dès qu'un compte différent est observé entre deux profils.
- Vérifier qu'un changement de profil local invalide les autosaves obsolètes et que les champs Alliance, héros, robots, analyses, progression et langue suivent le profil sélectionné.
- Si l'exigence de confidentialité par session est retenue, ajouter avant livraison un test UI démontrant que les profils d'un autre compte sont masqués pendant et après la transition ; ce comportement n'est pas présent dans le modèle actuel.

### Vérifications finales — robots

- Vérifier les alias canoniques Hercules α/Alpha et Phantom Cat/Chat Fantôme, les accents/casse/ponctuation, Valiant distinct de Scorpio et deux noms inconnus non fusionnés.
- Vérifier la priorité des valeurs fiables, le remplacement d'une valeur de record incertain par une capture fiable, le remplissage des champs absents et la fusion des compétences.
- Vérifier l'isolement de la liste de robots entre deux `SavedPlayerProfile` lors de la sauvegarde ZIP et de la restauration.
- Ne pas tester ni annoncer la préservation de portrait URI ou la provenance manuelle par champ comme garantie cible : ces champs n'existent pas dans `RobotRecord` actuel. Si ces fonctions sont retenues, créer d'abord une décision de modèle/migration puis les tests dédiés.

### Validation finale — extraction bâtiments et cartes robots

- Après conception du modèle `buildingLevels` par profil : tester séparément chaque identifiant de bâtiment, niveaux abrégés `Ур.` russes avant/après le nom, bâtiments voisins et absence de fuite de niveau vers le QG ; inclure les 10 bâtiments historiques du test.
- Après raccordement de l'OCR robot : vérifier séparation des cartes, titres de bâtiments coupés sur 2/3 lignes, rareté/niveau/puissance/bonus/compétences localisés, aucune donnée empruntée à la carte suivante, et compatibilité avec `RobotRecord` + sauvegarde/restauration ZIP.
- Ne pas réutiliser les anciens tests qui référencent `LocalOcrExtraction.buildingLevels` ou `.robots` tant que ces champs n'existent pas dans le modèle cible.

### Tests finaux — UsageStats et localisation

- UsageStats : tester la résolution temporelle des événements, pause/stop, verrouillage/non-interactif, événements absents ou désordonnés, permission absente puis révoquée pendant `queryEvents`, exception de sécurité, arrêt effectif du service et absence de package en cache périmé. Compléter par essais sur Android 26, 33, 34 et 35.
- Localisation UI : la liste actuelle du sélecteur est FR/TR/RU/ZH/DE/EN (six langues). Ne pas compter les routes OCR JA/KO ni les alias OCR ES/IT comme langues d'interface.
- Pour chaque langue sélectionnable, vérifier écrans, textes de service, notifications, dialogues, erreurs et contenu dynamique (prérequis, niveaux, coûts, ressources, robots). L'italien reste hors sélecteur tant qu'une décision produit ne l'ajoute pas.

