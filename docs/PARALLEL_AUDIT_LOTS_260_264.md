# Lots 260 à 264 — compatibilité Android et préparation des validations

Branche : `android/rebuild-from-main`
HEAD de départ : `bbd1aa89f9c8b6201832dc96619fbb9e8b21b472`
Fichiers contrôlés : `android/app/build.gradle.kts`, `android/build.gradle.kts`, `android/gradle.properties`, `AndroidManifest.xml`, `.github/workflows/android-apk.yml`.
Aucun build, test, workflow ou installation appareil lancé.

## Lot 260 — configuration SDK et version Android
**ÉTAT : CONFIGURATION ACTUELLE IDENTIFIÉE ; ANDROID 16 NON VALIDÉ.**

- `compileSdk = 35), `targetSdk = 35), `minSdk = 26`.
- Java 17, Kotlin/JVM 17, Android Gradle Plugin 8.8.0, Kotlin 2.1.0.
- Le workflow installe la plateforme Android 35 et build-tools 35.0.0.
- Android 16 peut exécuter une application ciblant 35, mais cette configuration ne constitue pas un test de compatibilité Android 16 ni une validation des comportements associés au ciblage API 36.

**À FAIRE :** tester sur Android 14/15/16 avec target 35 d'abord ; décider ensuite si le projet doit passer à compile/target 36. Ne pas augmenter targetSdk sans revue des services au premier plan, notifications, MediaProjection, permissions et changements de comportement.

## Lot 261 — services, capture et permissions
**ÉTAT : DÉCLARATIONS MANIFEST PRÉSENTES ; TESTS APPAREIL MANQUANTS.**

Le manifeste déclare :
- `PACKAGE_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, `POST_NOTIFICATIONS` ;
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION` ;
- `GameForegroundMonitorService` avec `specialUse|mediaProjection` et sous-type explicatif ;
- activité de consentement MediaProjection non exportée ;
- aucun AccessibilityService déclaré ; capture annoncée comme volontaire après validation système.

**À VALIDER :** démarrage/arrêt service, permission Usage Access révoquée, notification refusée, capture annulée, arrêt forcé, retour arrière, changement de configuration et Android 14/15/16. Vérifier la conformité réelle du type de service avec chaque opération, pas uniquement la déclaration XML.

## Lot 262 — workflow CI : couverture réelle
**ÉTAT : UNITAIRES RELEASE + LINT PRÉVUS ; TESTS INSTRUMENTÉS ABSENTS DU WORKFLOW.**

Le workflow actuel :
- se déclenche manuellement sur la branche cible ;
- exige les quatre secrets de signature ;
- exécute `testReleaseUnitTest` et `lintRelease` ;
- archive les rapports avec `if-no-files-found: warn` ;
- assemble et vérifie l'APK signé.

Aucune tâche `connectedAndroidTest` ni émulateur n'est configuré dans ce workflow. L'archive des rapports tolère l'absence de fichiers, ce qui ne prouve pas qu'une suite de tests a réellement tourné.

**À FAIRE :** ajouter une étape stricte de preuve des résultats unitaires et un parcours instrumenté/émulateur distinct, mais uniquement pendant la phase K/N autorisée. Garder les validations physiques téléphone/tablette séparées.

## Lot 263 — signature et mise à jour tablette
**ÉTAT : GARDE-FOUS PRÉSENTS ; IDENTITÉ APK À CONFIRMER AU FINAL.**

- Le workflow refuse de produire un APK debug si les secrets de signature sont absents.
- Il vérifie le keystore, mot de passe et alias.
- Le code applicationId reste `com.landsofjail.assistant`.
- Le `versionCode` du workflow est `4000 + GITHUB_RUN_NUMBER), donc supérieur à la version installée connue 1897.
- Le build gradle seul a un fallback `versionCode = 2) si aucune propriété n'est passée ; il ne faut donc pas utiliser une compilation locale par défaut pour mettre à jour la tablette.
- Le certificat doit rester identique à celui de l'APK installé ; la présence du même alias ne suffit pas à prouver la même clé.

**À FAIRE :** comparer le certificat SHA-256 du nouvel APK à celui de l'APK installé/ancien artifact, vérifier package et versionCode, puis installer en mise à jour sans désinstallation. Ne jamais effacer les données tablette.

## Lot 264 — protocole de validation sans risque
**ÉTAT : À EXÉCUTER EN PHASE FINALE UNIQUEMENT.**

Ordre requis :
1. Tests unitaires Release + lint avec rapports non vides.
2. Tests instrumentés/émulateur et tests de services/capture.
3. Vérification signature, applicationId, versionCode, SHA-256 et taille APK.
4. Sauvegarde ZIP vérifiée du téléphone source.
5. Restauration sur tablette après sauvegarde préalable de son état.
6. Comparaison profils, héros, robots, ressources, puissance, progression, routines, historiques et images.
7. Répéter après redémarrage et vérifier que le téléphone source est intact.
8. Seulement après validation explicite, décider du maintien ou retrait de l'ancien téléphone.

Aucune désinstallation ni effacement de données avant cette validation.

## Prochaine vague
- 265–269 : navigation globale, logout et transitions profil/compte.
- 270–274 : priorités de transfert et liste des tests bloquants.
- 275–279 : sécurité notifications/FCM lors de changement de compte et départ d'alliance.

Aucun test/build/Actions/APK exécuté, aucun secret consulté/modifié, aucune donnée joueur touchée. `main` intacte. Lots K et N réservés à la phase finale.
