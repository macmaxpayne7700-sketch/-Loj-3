# Réconciliation des branches historiques — Android

Date de consolidation : 12 décembre 2026  
Branche cible : `android/rebuild-from-main`  
Registre maître : issue #5

## Règles

- Aucune fusion globale des branches historiques.
- Aucun changement sur `main` ni sur les branches historiques.
- Un chemin absent ne signifie pas automatiquement une fonction perdue : comparer le comportement et les données.
- Une migration Supabase ne se copie ni ne se rejoue sur la seule base de son nom.
- Les tests instrumentés et les tests unitaires non exécutés restent « à valider », jamais « réussis ».

## Branches comparées

Les quatre branches historiques identifiées sont les variantes `audit/amelioraciones-android` et `audit/ameliorations-android` dans GitHub 1 (`Macfly125/Land-of-jail-assistante-`) et GitHub 2 (`macmaxpayne7700-sketch/-Loj-3`). La cible de travail est la branche `android/rebuild-from-main` de GitHub 2.

## Décisions fonctionnelles

| Famille historique | Décision sur la cible |
|---|---|
| Capture en continu / `ScreenshotAnalysisWorker` | Ne pas porter directement : dépend de l'ancien stockage plat, d'un backend Gemini/Render codé en dur et d'une file différente. La capture actuelle ponctuelle et sa file durable restent la base. Le traitement différé après fermeture est un chantier distinct. |
| Capture/restauration instrumentée | Réécrire pour les contrats actuels : autorisation MediaProjection, file durable, redémarrage, ownership et nettoyage. L'ancien test n'est pas compatible tel quel. |
| Smoke test MainActivity et listes Compose | Réécrire sur l'interface actuelle ; les anciens tests ne valident pas les écrans de la cible. |
| OCR russe | Conserver le moteur Tesseract local de la cible ; réécrire le test instrumenté d'inclusion du modèle dans l'APK et de reconnaissance hors ligne. |
| Stores progression/Forticlad | La cible utilise `ProgressionPlayerProfile` et le stockage par profil ; ne pas recopier les anciens stores. Reste à prouver la migration des vraies fixtures DataStore/Forticlad des anciennes versions. |
| Fusion robots | Garder `mergeRobotRecords` de la cible, mais équivalence incomplète : l'ancien modèle pouvait marquer un champ OCR incertain individuellement ; la cible porte l'incertitude au niveau du record. Arbitrer si la provenance par champ doit être réintroduite. |
| Ownership local / Workspace | Composants historiques absents. Réimplémenter l'invariant avec adoption explicite et réversible avant d'étendre la synchronisation multi-comptes. Ne jamais associer automatiquement des profils locaux à un autre compte connecté. |
| Mise à jour APK intégrée | Ancien code lié aux Releases GitHub 1, non portable. Toute nouvelle implémentation devra contrôler package, certificat, intégrité, version et provenance GitHub 2. |
| Catalogues progression, recherche, Forticlad, SvS, entraînement | La cible possède des implémentations et tests renommés/modernisés ; comparer les règles métier, pas les noms de fichiers. |
| Workflows historiques de veille/IA | Écarter les cron et déclenchements automatiques coûteux. Le workflow Android manuel de la cible est la référence pour les contrôles finaux. |
| `validate-coach.yml` | Workflow backend Node/TypeScript (npm ci + lint), déclenché par push/PR sur fichiers serveur. Pas un contrôle Android. Ne pas porter tant que le chantier Web/backend est en pause. |
| Documentation FCM | Source utile, mais vérifier et corriger les références avant réutilisation : elle indique la migration `20261208110000_alliance_push_tokens.sql`, tandis que l'historique Supabase distant consulté contient `20261209090443_alliance_push_tokens`. |
| Architecture mobile / déploiement backend | Conserver les principes Android natif et fonctionnement local ; réviser les affirmations Render/Vercel/Express selon le backend réellement maintenu avant de publier cette documentation comme vérité actuelle. |

## Matrice des tests historiques

L'inventaire des quatre branches a été revérifié sur leurs arbres GitHub : GitHub 2 `audit/ameliorations-android` contient 41 fichiers de tests Kotlin (13 chemins communs à la cible, 28 chemins historiques sans chemin identique) ; GitHub 1 `audit/ameliorations-android` en contient 33 (13 chemins communs, 20 chemins historiques sans chemin identique) ; GitHub 2 `audit/amelioraciones-android` contient un test distinct `AccountBackupArchiveTest.kt` ; GitHub 1 `audit/amelioraciones-android` n'a aucun fichier `src/test` Kotlin. La cible actuelle contient 33 fichiers. Les 13 chemins communs ne prouvent pas à eux seuls l'équivalence des assertions. Les deux inventaires anglais et le test ZIP espagnol doivent être rapprochés des contrats actuels, sans compter deux fois les mêmes chemins.

Tests/invariants historiques à rapprocher en priorité :
| `AccountBackupArchiveTest` (branche espagnole GitHub 2) | `PlayerProfileBackupArchiveTest` et les contrôles d'export/import dans `LandsOfJailApp` | Remplacement de l'ancien format mono-compte par l'archive multi-profils actuelle. Profils, routines et secrets sont couverts par la cible ; le round-trip d'une routine personnalisée en pause vient d'être ajouté. Les captures historiques sont archivées, mais la file d'analyse en attente n'est pas transférée : l'export cible refuse tant qu'une capture ou une analyse reste en attente. L'ancien journal de reprise couvrait deux magasins de préférences ; la cible utilise un seul commit atomique pour le snapshot de profil/routines/progression, avec nettoyage des images orphelines au démarrage. Il reste à exécuter les tests et à simuler une mort de processus au point d'import. |
- `LocalProfileOwnershipPolicyTest` et tests Workspace : ownership, migration et namespaces.
- `IdempotentHistoryTest` : absence de doublons lors des restaurations/reprises.
- `RobotProfileMergeTest` / `RobotIdentityTest` : alias, valeurs fiables et incertaines, identité stable.
- `RussianBuildingAbbreviationOcrTest` : abréviations russes réellement rencontrées.
- `AllianceAnnouncementSecurityTest` : autorisations et contenu d'annonce.
- Tests instrumentés capture/restauration, MainActivity, listes Compose et OCR russe.

Les tests cibles déjà présents (par exemple `RobotRecordMergeTest`, `AlliancePushVisibilityTest`, `OcrLanguageRoutingTest`, `LegacyProfileMigrationTest`, `BackupStorageCoordinatorTest`, catalogues et calculateurs) restent la base. Les assertions manquantes doivent être portées vers leurs nouveaux contrats, pas les anciens fichiers complets.

## Supabase : rapprochement strictement en lecture seule

Le projet distant `land-of-jail-assistant` expose 34 migrations appliquées. La branche historique GitHub 2 examinée contient 24 fichiers SQL : 9 versions correspondent exactement à l'historique distant et 15 portent une version différente. Le projet distant possède également des migrations absentes de la branche historique.

La liste des versions n'établit pas l'équivalence du SQL. Les 15 différences doivent être comparées au contenu exact des migrations appliquées et aux objets distants (tables, RPC, grants, RLS) avant toute décision. Ne pas copier/rejouer ces migrations et ne modifier aucune donnée, politique ou schéma pendant cette réconciliation.

## Ownership cloud — concurrence de restauration (12 décembre 2026)

Le chemin de restauration cloud relisait auparavant la session et le registre d'ownership avant d'entrer dans `BackupStorageCoordinator.withExclusive`. Une autre opération pouvait donc modifier le registre entre cette lecture et le commit, puis être écrasée par le snapshot obsolète. La vérification de session et la lecture du registre sont désormais effectuées dans la section exclusive, juste avant la construction du même `SharedPreferences.Editor` que le profil restauré. Le payload du profil, le profil actif, l'historique Gorille et le marqueur de propriétaire restent appliqués par un seul `commit()`.

Les tests de store ajoutés couvrent le fait que les deux parties d'une restauration ne deviennent visibles qu'après le commit et qu'une adoption rejetée ne persiste aucun marqueur. Ces tests sont écrits mais non exécutés. La lecture de session ne verrouille pas le mécanisme interne de changement de session ; cette correction réduit la fenêtre de course et empêche surtout l'écrasement d'un registre d'ownership plus récent, mais une garantie atomique entre le stockage d'authentification et les préférences de profils nécessiterait un verrou partagé au niveau du dépôt d'authentification.

## Conditions de clôture du point 2

- [x] Arbres des branches historiques et de la cible inventoriés.
- [x] Grandes familles Android historiques classées : porter, adapter, remplacer ou écarter.
- [x] Workflows historiques classés selon leur rôle et leur coût.
- [x] Nombre de tests historiques/cible comparé ; manques instrumentés explicités.
- [x] Migrations Supabase inventoriées et rapprochées par version en lecture seule.
- [ ] Comparer assertion par assertion les 13 paires de tests de même nom (comparaison partielle seulement ; les équivalences déjà prouvées ne clôturent pas les paires restantes).
- [ ] Comparer les 29 chemins de tests historiques uniques sans correspondance exacte dans la cible (après dédoublonnage des deux branches anglaises et ajout du test ZIP espagnol), puis enregistrer une décision par test ; matrice exhaustive non terminée.
- [ ] Exécuter les 7 fixtures Robolectric progression/Forticlad déjà ajoutées, puis terminer les invariants de workspace/ownership (adoption explicite, séparation invité/compte, changement de compte pendant synchronisation).
- [x] Comparer le SQL appliqué des 24 migrations historiques et les objets distants, sans écriture : 19 équivalences exactes après normalisation, 3 écarts de présentation et 2 écarts de contenu documentés. Les 15 versions divergentes sont donc rapprochées ; aucun SQL n'a été rejoué. L'écart de validation antislash reste un correctif sécurité distinct à traiter.
- [x] Vérifier les différences restantes des ressources/docs GitHub 1 vs GitHub 2, puis consigner les décisions de conservation/archivage.

## Interdictions conservées pour cette phase

Aucun test, build, APK, workflow Actions, déploiement ou migration Supabase n'est lancé dans le cadre de la réconciliation. La phase de validation complète et la génération APK restent réservées à la fin du chantier.


## Rapprochement détaillé — tests historiques sans chemin identique (lot A)

Comparaison du contenu des tests historiques avec les tests et modèles actuels, sans exécution :

| Test historique | Équivalent actuel constaté | Décision / écart |
|---|---|---|
| `IdempotentHistoryTest` | `CaptureAnalysisQueueStoreTest` vérifie les IDs de file dupliqués et la récupération du premier élément valide. | Couverture seulement partielle : la file de capture n'est pas l'historique métier. Les garanties remplacement/préfixe/limite/ID vide de `prependOrReplaceById` ne sont pas prouvées par ce test cible. À réécrire si cette fonction ou cet historique existe encore ; sinon documenter la suppression du contrat. |
| `LocalProfileOwnershipPolicyTest` | `ProfileOwnershipRegistryTest` (12 tests) + `ProfileOwnershipStoreTest` (7 tests Robolectric) couvrent désormais les états invité/non réclamé/compte, les UUID, l'adoption conditionnée, la persistance, la restauration cloud et les changements de compte. | Remplacement partiel intégré ; les tests ne sont pas exécutés. Reste l'interface d'adoption réelle (ZIP vérifié + empreinte + confirmation), l'état de transition du workspace et les tests d'intégration de lot multi-profils. |
| `WorkspaceMigrationPolicyTest` | `LegacyProfileMigrationTest` vérifie la priorité des données actuelles, la fusion des champs absents, la conservation de l'espace alliance et le blocage après restauration ZIP. | Remplacement partiel uniquement. Il ne couvre pas l'autorisation explicite, l'empreinte du snapshot, la sauvegarde vérifiée, le refus d'un autre propriétaire, l'espace cible déjà occupé ni les types/clefs autorisés. |
| `WorkspaceStorageNamespaceTest` | Aucun namespace par propriétaire dans le stockage cible. | Ancienne architecture non portée ; les tests de collisions/isolement restent requis si le stockage multi-comptes est introduit. Ne pas recopier le namespace historique sans adapter les clés et magasins actuels. |
| `WorkspaceTransitionStateTest` | Aucun état de transition Workspace équivalent identifié. | Écart fonctionnel : lors d'un changement de compte, masquer l'ancien espace jusqu'au chargement du bon propriétaire. À réintroduire avec le futur flux d'ownership, pas comme portage isolé. |
| `RobotIdentityTest` | `RobotRecordMergeTest` couvre les alias Hercules/Phantom Cat et la déduplication ; `RobotPortraitMatcherTest` couvre les identités du catalogue de portraits. | Couverture partielle : les tests actuels ne reprennent pas explicitement toutes les identités canoniques, les noms inconnus distincts, Valiant/Scorpio et l'exclusion de l'enregistrement édité. Ajouter ces cas au test de fusion si le contrat reste utilisé. |
| `RobotProfileMergeTest` | `RobotRecordMergeTest` vérifie la préservation des valeurs manuelles, le remplissage des champs absents, les alias et les compétences. | Écart confirmé : le modèle cible utilise `incertain` au niveau du record et ne conserve pas l'incertitude par champ de l'ancien `champsIncertains`. Les cas portrait/JSON/isolation entre profils de l'ancien test ne sont pas couverts par ce test cible. Décision métier requise avant d'affirmer l'équivalence. |
| `RussianBuildingAbbreviationOcrTest` | `ScreenRecognitionEngineTest` reconnaît certains libellés russes de catégorie ; `ProgressionPlayerProfileTest` teste les alias de bâtiments après extraction. | Pas d'équivalent pour l'extraction OCR des niveaux abrégés russes (QG/cuisine, entrepôt/caserne, porte, cellule, communications, usine). Manque à réécrire avec corpus anonymisé et valeurs attendues. |
| `AllianceAnnouncementSecurityTest` | `AlliancePushVisibilityTest` ne vérifie que la visibilité locale des notifications selon session/permission/contenu. | Aucun équivalent pour les invariants serveur RLS, les droits R4/R5, les destinataires dérivés de l'alliance et la séparation composeur/inbox. Ne pas confondre visibilité push et sécurité d'annonce ; vérifier le SQL/RPC cible et créer des tests adaptés. |
| `LocalProfileBackupTest` | `PlayerProfileBackupArchiveTest` couvre intégrité SHA-256, identité/nom de profil, chemins ZIP et non-remplacement en cas de rejet. | Couverture partielle : le backup ZIP est un format de transfert local, pas le backup signé/lié à un compte de l'ancien contrat. Ne pas considérer les tests ZIP comme preuve de propriété du compte. |
| `RobotProfileSnapshotTest` | `RobotRecordMergeTest` couvre la fusion ; `PlayerProfileBackupArchiveTest` couvre la sérialisation/import-export de profils. | Couverture indirecte seulement : aucune paire de tests ne reprend explicitement l'isolement des robots entre deux snapshots, la sérialisation de provenance/incertitude et l'exclusion d'un alias pendant l'édition. Ajouter ces assertions au bon test cible. |
| `ResourceNameMatcherTest` | `ProgressionPlayerProfileTest` couvre les alias de ressources localisés, les conflits confirmés/non confirmés et les six familles de ressources ; `OcrNumericParsingTest` couvre les quantités. | Couverture métier largement remplacée pour les stocks de progression, mais le contrat historique `ResourceNameMatcher.matchesWardenCost` n'est pas démontré comme équivalent pour tous les noms proches/inconnus (ex. Seafood/food, Wooden/wood). Ajouter quelques tests anti-faux-positifs au résolveur actuel si cette entrée reste utilisée. |

Ce lot confirme que les tests historiques Workspace/ownership ne sont pas remplacés par la simple migration legacy actuelle. Les risques déjà consignés dans les lots CW–CZ et DI–DJ restent ouverts. Aucune fonction historique n'a été copiée et aucun test n'a été exécuté.


## Rapprochement détaillé — tests historiques sans chemin identique (lot B)

| Test historique | Équivalent actuel constaté | Décision / écart |
|---|---|---|
| `AppLanguageTest` | `OcrLanguageRoutingTest` valide le routage OCR et les codes régionaux, pas les libellés, rôles, conseils et rangs de l'interface. | Pas d'équivalent fonctionnel complet. Les langues IT/JA/KO et les conseils événementiels doivent être vérifiés dans le code/UI actuel ; ne pas déduire leur présence du seul routage OCR. |
| `CalculatorDataResolverTest` | `ProgressionCoachTest` et `ProgressionPlayerProfileTest` testent les modes manuel/automatique/mixte, la priorité des observations confirmées, les conflits, l'isolation des profils et la conservation de l'historique. | Remplacement métier substantiel ; vérifier les cas précis de reset d'override et d'égalité d'horodatage dans la suite cible avant de clore la paire. |
| `EventStrategyGuidanceTest` | Aucun test cible correspondant au calcul offensif Cage, à la sélection des participants et aux effets de compétences W1. | Écart non remplacé. Les conclusions historiques Ada/Edwin et le score Cage ne doivent pas être considérés comme testés sur la cible ; décision produit/test à prendre si cette fonction est encore attendue. |
| `ForticladCatalogTest` | `ForticladCostCatalogTest` vérifie 7 bâtiments, 10 paliers, valeurs FC9/FC10 et coûts positifs. | Remplacement partiel avec un catalogue et une nomenclature différents. Les anciennes règles de sources, coûts intermédiaires, calcul de stock manquant et bornes doivent être comparées aux données cibles ; ne pas recopier l'ancien catalogue. |
| `ForticladSelectionTest` | Aucun test cible dédié aux sélections niveau actuel/cible et paliers terminés. | Manquant : les bornes, la normalisation après changement de niveau et le maintien d'une cible valide restent à couvrir si cette sélection existe encore dans l'écran actuel. |
| `GameModelsConfirmedValuesTest` | `ProgressionPlayerProfileTest` couvre niveaux/stocks confirmés, observations incertaines, alias localisés et migrations de schéma ; `ProgressionCoachTest` couvre les calculs basés sur stocks confirmés. | Remplacement substantiel pour les données progression. Les scénarios historiques de fusion de puissance globale avec niveaux de bâtiments doivent rester vérifiés séparément dans le modèle actuel. |
| `HeroProfileUpdateTest` | Aucun test cible spécifique de fusion des champs héros et compétences. | Manquant : conservation des valeurs fiables, incertitude par champ, compétences de catégories différentes et mise à jour d'un seul héros doivent être réévaluées. |
| `ServiceLocalizationTest` | Aucun test cible de traduction des libellés de service. | Manquant. Les chaînes de notification/service et les replis de langue ne sont pas prouvés par les tests OCR. |
| `UsageStatsDetectorTest` | `UsageForegroundEventStateTest` teste le réducteur d'événements et l'ordre temporel, pas l'intégralité de l'adaptateur Android UsageStats. | Remplacement partiel : la détection des sorties explicites, écran verrouillé/non interactif, filtrage de package, révocation Usage Access et absence de cache périmé doivent rester dans les tests/adaptateurs cibles. |
| `ItalianCaptureLocalizationTest` | Aucun test cible équivalent dans l'inventaire des 30 tests. | Couverture manquante pour les catégories, ressources et équipements en italien ; vérifier les fonctions de localisation actuelles et ajouter des tests si elles sont encore exposées. |
| `LegacyUiTranslationDictionaryTest` | Aucun test cible de dictionnaire UI dynamique et de parité linguistique. | Manquant. L'ancien contrôle des 143 chaînes et 61 fragments par langue ne doit pas être réputé couvert par les tests de progression/OCR. |
| `LocalizedPowerFormattingTest` | Aucun test cible de formatage de puissance et fragments dynamiques localisés. | Manquant, notamment séparateurs, pluriels russes et absence de repli anglais pour les langues prioritaires. |
| `ProgressionCoachLocalizationTest` | `ProgressionCoachTest` vérifie les calculs et quelques libellés de ressources, pas les messages d'erreur, noms d'unités, durées et traductions natives JA/KO. | Couverture métier présente, couverture de localisation non démontrée. Ajouter une suite de localisation ciblée si ces langues restent supportées. |
| `SecondaryDynamicLocalizationTest` | Aucun test cible de traduction des prérequis, coûts et quantités de robots en DE/TR/ZH. | Manquant. Vérifier la parité des fragments dynamiques dans le code actuel avant de réintroduire ou d'archiver ces traductions. |

Précision sur UsageStats : le réducteur cible corrige l'état courant à partir des transitions, mais il ne remplace pas les tests de l'adaptateur Android ni les scénarios de révocation de permission. Précision sur Forticlad : le catalogue cible de coûts n'est pas le même contrat que l'ancien catalogue de progression ; le rapprochement des données doit rester séparé de la comparaison des tests.


## Rapprochement détaillé — tests OCR historiques sans chemin identique (lot C)

| Test historique | Équivalent actuel constaté | Décision / écart |
|---|---|---|
| `LandsOfJailOcrParserTest` | `OcrNumericParsingTest`, `OcrCategoryRoutingTest` et `ScreenRecognitionEngineTest` couvrent respectivement les nombres, quelques catégories et la prudence de classification. | Couverture partielle et de granularité différente. L'ancien fichier contenait des cas d'extraction de puissance, ressources, VIP/HUD, bâtiments, niveaux localisés, héros, robots, équipements et statistiques multi-colonnes. Les tests de classification ne prouvent pas que les champs extraits sont exacts ni qu'ils restent attachés au bon panneau. Construire une suite parser cible à partir des cas encore supportés, avec données anonymisées et valeurs attendues. |
| `RobotOcrBoundaryTest` | `RobotRecordMergeTest` teste la fusion après extraction ; `RobotPortraitMatcherTest` teste l'identification de portraits ; `ScreenRecognitionEngineTest` teste la catégorie d'écran. | Aucun équivalent direct pour les frontières de cartes robots. Les anciens cas vérifiaient l'absence de fuite de niveau/puissance/bonus/compétences entre cartes, la séparation robot/bâtiment, les alias, les libellés multilingues et les identités Valiant/Scorpio. Ces garanties OCR ne sont pas prouvées par les tests de fusion ni par le classifieur. À réécrire dans une suite parser dédiée avant validation finale. |

Les 29 chemins historiques uniques sans correspondance exacte sont classés dans les lots A, B et C ou dans l'inventaire instrumenté déjà décrit. « Classé » ne signifie pas « équivalent » : les écarts listés restent des travaux ouverts et aucun test n'a été exécuté.


## Comparaison des 13 paires de tests de même chemin — clôturée

Le rapprochement des arbres Git confirme 13 chemins communs entre les 46 tests historiques et les 30 tests actuels :

- **10 fichiers strictement identiques par blob SHA** : `SeasonalLauncherIconTest`, `OnDeviceIdeaTranslatorTest`, `ProgressionCoachTest`, `ResearchCatalogTest`, `ResearchPlannerTest`, `SvSScoreCalculatorTest`, `TroopTrainingCatalogTest`, `RobotPortraitMatcherTest`, `ScreenRecognitionEngineTest` et `AllianceVerificationTimestampTest`. Aucun changement d'assertion entre ces versions.
- **`GiftCodeRepositoryTest`** : les 23 tests historiques sont conservés avec les mêmes noms et assertions essentielles ; la cible ajoute 3 tests de lecture bornée (limite exacte, dépassement, limite non positive). Aucun test historique n'a été retiré dans cette paire.
- **`ProgressionPlayerProfileTest`** : 40 noms de tests conservés ; l'assertion de round-trip complète est adaptée au schéma cible qui ajoute `calculatorObservations`, avec contrôle explicite de la migration des observations Warden Office niveau 16 et bois 500. Adaptation cohérente avec le nouveau schéma, pas une perte de couverture.
- **`ProgressionCatalogTest`** : différences métier confirmées et détaillées plus haut : cible Gate limitée au niveau 7 alors que l'historique documente des durées/coûts connus aux niveaux 8–10 ; plusieurs plafonds de bâtiments cash-only sont également plus bas sur la cible. Le test historique n'est pas interchangeable ; les données doivent être arbitrées séparément, sans réintroduire de coûts estimés comme valeurs exactes.

Les 13 paires sont donc comparées ; 10 sont identiques, une conserve les assertions avec 3 ajouts, une est adaptée au nouveau schéma et une révèle des différences de catalogue métier à arbitrer.


## Migration réelle progression / Forticlad — code et fixtures ajoutés, validation en attente

La comparaison initiale a révélé que la cible ne lisait pas le fichier historique `progression_profile_<id>.preferences_pb` ni l'inventaire séparé `forticlad_inventory_<id}`. Cette lacune est maintenant traitée dans le code de la branche active :

1. `ProgressionProfileMigration` lit la clé DataStore `profile_json`, l'ancien SharedPreferences `progression_profile_<id>` (clé `profile`) et l'inventaire Forticlad séparé.
2. La priorité est donnée au profil cible existant ; sinon au DataStore historique, puis à l'ancien SharedPreferences. Les quantités Forticlad ne complètent que les valeurs non confirmées/absentes et ne remplacent jamais une quantité confirmée du profil cible.
3. La validation d'identifiant reste stricte (`[A-Za-z0-9_-]{8,80}`). Un JSON corrompu ou appartenant à un autre profil interrompt le chargement sans créer de profil vide.
4. Le chargement du Coach est asynchrone. Les actions d'édition et la fusion des captures sont désactivées tant que la migration n'a pas réussi.
5. Le drapeau global `legacy_profile_migration_blocked_v1` posé par une restauration ZIP empêche également de fusionner le DataStore/Forticlad de l'appareil de destination dans le profil restauré. Les sources DataStore et SharedPreferences sont conservées. Le marqueur cible n'est écrit qu'après un commit réussi ; un marqueur déjà posé empêche de réimporter les anciens stocks lors des chargements suivants.

Sept scénarios ont été ajoutés à `LegacyProfileMigrationTest` avec Robolectric : migration DataStore + inventaire complet, priorité du profil actuel et complément Forticlad partiel, conservation d'un DataStore corrompu sans création de cible vide, migration de l'ancien SharedPreferences avec inventaire partiel, rejet d'un identifiant dangereux, non-réimport de sources anciennes après validation du marqueur et blocage de la fusion des anciens stores de destination après restauration ZIP.

**État restant avant clôture :** tests écrits mais non exécutés ; pas encore de simulation d'échec réel de `SharedPreferences.commit()`, d'arrêt du processus/reprise, de fixture historique vide ni de validation sur appareil avec sauvegarde préalable. La réconciliation des formats est donc corrigée dans le code, mais le point 2 reste ouvert jusqu'à la campagne de tests.


## Documentation et ressources visuelles — comparaison des branches clôturée

| Élément historique | État comparé à la cible | Décision |
|---|---|---|
| `docs/ANDROID_RESTORE_AUDIT_2026-12-09.md` (branche espagnole historique) | Le fichier existe bien dans `audit/amelioraciones-android`, avec cinq chantiers (export, import, images, cloud, dashboard) et plusieurs mises à jour jusqu'au 10 décembre. Il n'est pas présent dans la branche cible. | Conserver comme journal historique ; ses contrôles doivent être rapprochés du plan actuel `ANDROID_FINAL_TEST_AND_APK_PLAN.md` et du registre #5, pas recopier le journal complet. |
| `docs/FCM_SETUP.md` | Le guide indique la migration `20261208110000_alliance_push_tokens.sql`, alors que l'historique distant consulté expose `20261209090443_alliance_push_tokens`. | Réviser avant toute réutilisation ; ne pas appliquer la migration mentionnée sans comparaison SQL. |
| `android/BUILDING.md` | Décrit un déclenchement automatique du workflow Android et un repli Debug lorsque la signature stable manque. La cible utilise un workflow Release manuel et un workflow de contrôle Debug distinct ; le Release ne doit pas produire un APK de repli non signé stable. | Archiver ou réécrire pour refléter les workflows actuels avant de le présenter comme procédure. |
| `BACKEND_DEPLOYMENT.md` et section Render de `MOBILE_ONLY_ARCHITECTURE.md` | Décrivent Render/Express comme backend/API officiel actif. Le chantier Web/backend est en pause et ces affirmations ne sont pas la référence opérationnelle actuelle. | Conserver le principe Android natif/local-first ; réviser ou archiver les détails d'hébergement. |
| `docs/ocr/building-panel-ocr-contract.md`, `russian-ocr-engine-evaluation.md`, `screenshot-corpus-manifest.md` | Documents de référence utiles pour les frontières de panneaux, l'OCR russe et les règles d'admission du corpus. Ils contiennent des états de recherche/corpus historiques et ne prouvent pas à eux seuls la qualité actuelle de l'OCR. | Préserver comme sources de conception ; actualiser les états et les fixtures avant de les utiliser comme critères de validation actuels. |
| `docs/RECHERCHE_CAPTURES_JEU_2026-11-26.md`, `docs/RECHERCHE_SOURCES_LOJ_2026-11-25.md` | Registres de provenance des captures et sources communautaires, datés de novembre. | Préserver pour la traçabilité ; revalider chaque source/date avant d'intégrer une donnée de jeu. |
| `docs/IA_CONTINUE_GRATUITE.md` | Feuille de route IA local-first et sans coût obligatoire ; certaines options sont futures et ne doivent pas être prises pour des fonctions livrées. | Conserver comme orientation, sans déclencher de veille/cron ou de consommation API. |

### Ressources Android

Les ressources web (six captures racine, dix images AI Studio, cinq images applicatives et favicon) ont les mêmes blobs dans les branches historiques et la cible ; elles ne sont pas à recopier. L'inventaire `docs/ASSET_INVENTORY.md` est complété pour les icônes Android.

La cible contient l'icône de base et quatre variantes saisonnières (printemps, été, automne, hiver), et le test `SeasonalLauncherIconTest` couvre les douze mois. L'ancienne branche contient en plus `ic_launcher_viking.xml`, absent de la cible et sans alias ni test d'activation dans la cible : décision de ne pas le porter sans demande produit explicite. L'icône de base cible a également un blob différent de l'ancienne icône ; conserver le visuel cible actuel.

Le périmètre des docs et ressources comparés est consigné ; les documents historiques utiles restent des références à mettre à jour, pas des procédures actuelles.


## Supabase — comparaison du SQL appliqué et des objets distants (lecture seule)

La table distante `supabase_migrations.schema_migrations` conserve `statements`. Les 24 fichiers historiques ont donc été comparés au SQL appliqué, y compris les 9 dont le numéro de version correspond et les 15 dont le numéro diffère.

**Résultat des 24 comparaisons :**
- 19 migrations ont le même SQL après normalisation des commentaires et des espaces.
- 3 écarts sont de présentation uniquement (espaces/retours à la ligne/commentaires) : `alliance_r5_registration_and_transfer`, `secure_app_improvement_rpcs`, `alliance_important_message_metadata`.
- 2 écarts de contenu demandent une décision :
  - `app_improvement_requests` : le SQL enregistré à la version distante initiale crée les fonctions publiques en `SECURITY DEFINER`, alors que le fichier historique les sépare en fonctions privées et wrappers publics `SECURITY INVOKER`. La migration suivante `secure_app_improvement_rpcs` a ensuite rétabli la séparation attendue. L'état courant a été vérifié : fonctions privées `SECURITY DEFINER` avec `search_path = ''`, wrappers publics `SECURITY INVOKER`, exécution refusée à `anon`.
  - `private_app_improvement_attachments` : le fichier historique teste le caractère antislash simple avec le motif SQL `LIKE '%\\\\%'` (deux antislashs dans le littéral SQL) ; le SQL appliqué et la fonction distante actuelle utilisent `LIKE '%\\\\\\\%'` (quatre antislashs). Avec `standard_conforming_strings = on`, un test SQL en lecture seule confirme que le premier motif rejette un antislash simple, tandis que le motif distant ne rejette que deux antislashs consécutifs. Les autres contrôles de chemin (propriétaire, ID de demande, segment non vide, `..`) et la politique Storage limitant le premier dossier à `auth.uid()` sont présents. Aucun exploit n'a été démontré, mais la validation du chemin est plus faible que celle décrite par le fichier historique : conserver comme écart sécurité à corriger/revoir avant de réutiliser cette migration.

**Objets distants vérifiés :**
- RLS activée sur `alliances`, `alliance_members`, `alliance_join_requests`, `alliance_messages`, `alliance_member_notifications`, `alliance_push_tokens`, `app_improvement_requests`, `app_improvement_replies` et `storage.objects`.
- Les politiques consultées limitent les demandes d'alliance aux propriétaires/gestionnaires, les annonces aux officiers/développeurs, les notifications au destinataire encore membre, les jetons FCM à leur propriétaire et les pièces jointes au propriétaire de la demande/développeur.
- Les RPC publiques inspectées sont `SECURITY INVOKER`, sans exécution `anon`; les fonctions privilégiées résident dans `private`, sont `SECURITY DEFINER` avec `search_path = ''` et ne sont pas exécutables par `anon`. Le trigger de nettoyage des pièces jointes n'est pas directement exécutable par les rôles applicatifs.

Aucune migration, requête d'écriture, modification de politique, fonction ou donnée n'a été exécutée. Le rapprochement SQL et objets distants est terminé ; l'écart de validation antislash reste un point de correction distinct, non appliqué.


## Contrôle de l'ownership sur le parcours réellement actif — lot D

Lecture croisée effectuée sur le HEAD courant, sans modification du comportement :

- `LegacyProfileMigration.migrateIfNeeded()` vérifie bien `legacy_profile_migration_blocked_v1` et le retour immédiat après restauration ZIP est donc prévu. Le parcours d'import ZIP pose ce marqueur dans la même transaction que les profils et le restaure aussi lors du rollback : le risque antérieurement noté « marqueur peut-être absent après ZIP » est levé par le code actuel.
- En revanche, hors ZIP, `LandsOfJailApp` appelle la migration legacy pendant le chargement initial, avant toute preuve d'ownership local. La migration fusionne les préférences historiques dans le premier profil disponible (ou crée le profil principal) sans propriétaire invité/compte, sauvegarde vérifiée ni confirmation explicite. Le marqueur ZIP empêche une fusion précise, mais ne constitue pas un système général d'ownership.
- `CloudPlayerProfileBackupCard` prend toute la liste `localProfiles`, la valide et l'envoie à la session Supabase active. Le garde `CloudProfileBatchIdentity` empêche désormais la poursuite du lot si l'identité de session change entre les profils ; il ne vérifie toutefois pas à qui appartiennent les profils locaux. Un profil invité ou un ancien profil non attribué peut donc encore être envoyé au compte actuellement connecté.
- La restauration cloud ajoute/remplace un profil local, mais aucun marqueur de propriétaire local n'est encore attaché au stockage `player_profiles_v1`. Le modèle historique de namespace par compte n'est pas branché sur ce stockage.

### Décision P0

Ne pas réutiliser les quatre classes historiques telles quelles : leur allowlist de préférences et leurs namespaces ne correspondent pas au stockage multi-profils actuel. Avant de réactiver/étendre l'envoi cloud, concevoir un propriétaire au niveau de chaque profil (ou une collection strictement isolée), avec états « invité », « non attribué » et « compte UUID ». Les profils ZIP importés et les données legacy sans preuve restent non attribués ; ils ne sont jamais revendiqués par la seule présence d'une session. Une adoption vers un compte exige une sauvegarde ZIP vérifiée, une empreinte stable du snapshot, une confirmation explicite et un refus si le profil cible existe déjà ou appartient à un autre compte. Le lot d'envoi doit capturer l'identité du propriétaire local et celle de la session, puis revalider les deux avant chaque écriture et avant d'afficher la réussite.

### Tests bloquants à ajouter avant clôture du point 2

1. Données legacy non attribuées + compte A connecté : aucune adoption ni écriture cloud implicite.
2. Profil invité + compte A/B : aucun envoi tant que l'adoption n'a pas été confirmée.
3. Adoption refusée, snapshot modifié, backup non vérifié ou cible déjà occupée : aucun changement et source conservée.
4. Profil explicitement attribué à A + session B : aucun upload ni restauration vers l'espace local A.
5. Changement A vers B au milieu d'un lot : arrêt avant le profil suivant ; un lot partiel est signalé, jamais présenté comme atomique.
6. Restauration cloud : le profil restauré reçoit l'ownership de son compte source uniquement après validation de la session et de l'identifiant distant.
7. ZIP sur appareil vierge : profils récupérés comme données locales non attribuées/invitées, sans import automatique des anciennes préférences du nouvel appareil.

**Statut actualisé :** la politique, le registre persistant, le refus d'upload implicite et l'attribution atomique après restauration cloud sont maintenant intégrés sur `android/rebuild-from-main`. Les tests sont écrits mais non exécutés. L'adoption explicite des profils historiques/invités, les transitions de workspace et les tests d'intégration de synchronisation restent bloquants avant clôture du point 2. Le correctif est conçu pour le stockage actuel, sans copie des anciens fichiers.


## Ownership local — implémentation progressive (12 décembre 2026)

- `ProfileOwnershipRegistry` et ses 12 tests unitaires définissent les états `UnclaimedLegacy`, `Guest`, `Account(userId)` et `Invalid`, l'adoption explicite avec sauvegarde vérifiée/confirmation/empreinte stable, et le contrôle de compte lors d'une restauration cloud.
- `ProfileOwnershipStore` persiste les marqueurs dans `player_profile_ownership_v1`. Une préférence absente laisse les anciens profils non réclamés ; une préférence illisible ou corrompue bloque toute attribution. Le stockage utilise `commit()` et limite le registre à 100 profils. `ProfileOwnershipStoreTest` ajoute 4 tests Robolectric de persistance et de fermeture en cas de préférence corrompue ; ils ne sont pas exécutés.
- La création d'un nouveau profil enregistre désormais son état `Guest` avant de l'ajouter à l'état actif. En cas d'échec de persistance, la création est refusée.
- L'envoi cloud est désormais refusé avant la première écriture distante si un seul profil local n'est pas explicitement attribué au compte actuellement connecté. Cela protège les profils historiques et invités contre l'envoi implicite au compte du moment.
- Limite restante importante : l'écran d'adoption explicite n'est pas encore raccordé ; les anciens profils non réclamés et les profils invités restent donc volontairement non synchronisables. L'attribution locale après restauration cloud a depuis été ajoutée atomiquement (voir section suivante). Ne pas annoncer la synchronisation multi-comptes comme terminée.
- Les nouveaux fichiers de politique et de tests ont été ajoutés, puis le store et les deux points d'intégration ont été commités séparément. Aucun test, build, APK ou workflow Actions n'a été exécuté.



### Restauration cloud — attribution locale du propriétaire

- La lecture cloud conserve maintenant l'identifiant du compte authentifié qui a fourni les lignes, sous le filtre RLS Supabase.
- Cet identifiant accompagne le profil jusqu'au callback de restauration. Si le compte actif a changé depuis la lecture, la règle `assignRestoredCloudProfile` refuse la restauration.
- Le profil restauré et son marqueur `account:<UUID>` sont écrits dans le même `SharedPreferences.Editor` et le même `commit()`, sous `BackupStorageCoordinator.withExclusive`. Un échec du commit ne doit donc pas laisser l'attribution seule ni les données seules.
- Un profil déjà attribué à un autre compte ne peut pas être remplacé par cette restauration. L'attribution au compte propriétaire est vérifiée avant le commit.
- Trois tests Robolectric supplémentaires couvrent l'attribution persistée, le changement de compte et la non-réattribution d'un profil appartenant déjà à un autre compte. Ces tests ne sont pas exécutés.
- Limite restante : l'adoption explicite des profils invités/historiques avec export ZIP vérifié et empreinte de snapshot n'a pas encore d'interface ni de parcours intégré ; la synchronisation de ces profils demeure bloquée par conception.


### Vérification des branches de tests — inventaire corrigé

- GitHub 2 `audit/ameliorations-android` : 41 fichiers ; 13 mêmes chemins que la cible, 28 chemins historiques distincts.
- GitHub 1 `audit/ameliorations-android` : 33 fichiers ; 13 mêmes chemins que la cible, 20 chemins historiques distincts.
- GitHub 2 `audit/amelioraciones-android` : 1 fichier spécifique, `AccountBackupArchiveTest.kt`.
- Après dédoublonnage des deux branches anglaises, l'union des branches historiques contient 29 chemins de test absents du chemin exact de la cible ; ce sont les unités à classer, pas 49 (28 + 20) comptées séparément.
- GitHub 1 `audit/amelioraciones-android` : aucun test Kotlin sous `android/app/src/test`.
- Cible `android/rebuild-from-main` : 33 fichiers ; le dernier ajout de fonction de test ZIP ne crée pas de nouveau fichier.
- La comparaison des 13 paires communes reste partielle. Les nombres de chemins distincts des deux branches anglaises ne doivent pas être additionnés comme des fonctions uniques sans dédoublonner leurs contenus.

### Portage du test ZIP historique espagnol

- Le format historique mono-compte `AccountBackupArchive` est remplacé par `PlayerProfileBackupArchive` multi-profils. Les tests cibles couvrent les profils, les images de l'historique, les routines, le filtrage des secrets, les sommes SHA-256, le refus des captures inaccessibles et la non-substitution en cas d'archive invalide.
- La file d'analyses en attente n'est pas transportée dans le ZIP cible. Ce n'est pas une omission silencieuse : le parcours d'export refuse de démarrer ou de terminer si une capture, une analyse ou une validation est en attente. L'utilisateur doit terminer ou ignorer la file avant l'export.
- L'ancien test de journal d'import interrompu couvre deux magasins de préférences séparés. Le format cible regroupe profils, routines, progression et marqueurs de migration dans un seul `SharedPreferences.Editor.commit()` ; les images sont préparées avant ce commit et le nettoyage de démarrage retire les images orphelines. Le test de mort réelle du processus reste à ajouter.
- Un nouveau test vérifie le round-trip d'une routine personnalisée en pause (27 minutes, 7 minutes restantes, échéance nulle). Il est écrit mais non exécuté.


### Résultat intermédiaire — 13 tests à chemin identique

Comparaison des blobs et des noms de tests entre les deux branches anglaises et la cible :

- 8 fichiers sont strictement identiques en blob dans GitHub 1, GitHub 2 et la cible : `SeasonalLauncherIconTest`, `OnDeviceIdeaTranslatorTest`, `ProgressionCatalogTest`, `ResearchCatalogTest`, `SvSScoreCalculatorTest`, `TroopTrainingCatalogTest`, `RobotPortraitMatcherTest`, `AllianceVerificationTimestampTest`.
- `ProgressionCoachTest` et `ResearchPlannerTest` sont identiques entre GitHub 2 et la cible ; GitHub 1 avait respectivement 13 et 4 tests, contre 14 et 10 dans la cible (comptage direct des annotations `@Test`).
- `ScreenRecognitionEngineTest` est identique entre GitHub 2 et la cible ; GitHub 1 avait 25 tests, la cible en a 26 (ajout des libellés de puissance italien/japonais/coréen).
- `GiftCodeRepositoryTest` : GitHub 1 avait 21 tests, GitHub 2 en avait 23, la cible en a 26. Les ajouts cibles couvrent les variantes de casse et les limites de lecture de source ; aucune assertion historique n'a disparu par nom.
- `ProgressionPlayerProfileTest` : GitHub 1 avait 28 tests, GitHub 2 et la cible en ont 40. Les 12 ajouts cibles portent sur validation stricte du codec, migration schema 1/2, isolation des modes, observations confirmées/incertaines et inventaire Forticlad.
- Ces résultats comparent les blobs et les noms de fonctions de test. Ils ne remplacent pas la lecture ligne par ligne des assertions ni l'exécution : la case « comparaison assertion par assertion » reste ouverte.


## Rapprochement assertion-par-assertion — lot C (12/12/2026)

Relecture des fichiers complets sur GitHub 2 `audit/ameliorations-android` et la cible `android/rebuild-from-main` (sans exécution) :

| Paire | Constat vérifié | Statut |
|---|---|---|
| `ProgressionCoachTest` | Blobs strictement identiques ; mêmes fonctions et assertions. | Équivalence de fichier prouvée pour cette paire. |
| `ResearchPlannerTest` | Blobs strictement identiques ; mêmes fonctions et assertions. | Équivalence de fichier prouvée pour cette paire. |
| `ScreenRecognitionEngineTest` | Blobs strictement identiques ; mêmes fonctions et assertions. | Équivalence de fichier prouvée pour cette paire. |
| `GiftCodeRepositoryTest` | Les 23 fonctions historiques sont conservées dans la cible. Trois tests supplémentaires couvrent la limite configurée de contenu (valeur exacte acceptée, dépassement rejeté, limite non positive rejetée). | Équivalence des scénarios historiques au niveau des noms ; comparaison des corps/assertions restant à terminer. Ajouts de robustesse identifiés, non exécutés. |
| `ProgressionPlayerProfileTest` | 40 fonctions dans chaque version et mêmes noms de fonctions ; le blob cible diffère. La cible porte le codec strict, les observations/provenances, la migration de schéma, l'isolation du mode par profil et les règles Forticlad. | Le simple appariement des noms ne prouve pas l'équivalence des assertions. Comparaison des corps et des assertions restant à terminer. |

Ce lot prouve donc trois équivalences intégrales supplémentaires parmi les 13 paires de même chemin. Il ne clôt pas encore le rapprochement des cinq paires qui diffèrent ni les versions GitHub 1. Aucun test n'a été exécuté, aucun build/APK/Actions n'a été lancé et aucune migration Supabase n'a été rejouée.


### Vérification croisée avec GitHub 1 — lot D

Comptage direct des fonctions annotées `@Test` et comparaison des noms entre GitHub 1 `audit/ameliorations-android` et la cible :

| Fichier | GitHub 1 | Cible | Tests cibles sans homonyme GitHub 1 | Tests GitHub 1 absents de la cible |
|---|---:|---:|---|---|
| `ProgressionCoachTest` | 13 | 14 | `japaneseAndKoreanResourceNamesAreCanonicalizedForCostsAndStocks` | Aucun |
| `ResearchPlannerTest` | 4 | 10 | Six ajouts : prerequisite déjà au-dessus du niveau requis ; cible déjà au maximum entier ; arrondi exact des diamants ; précision des durées longues avec bonus de recherche et retour ; précision maximale du coût diamants. | Aucun |
| `ScreenRecognitionEngineTest` | 25 | 26 | `recognizesItalianJapaneseAndKoreanNumericPowerLabels` | Aucun |
| `GiftCodeRepositoryTest` | 21 | 26 | Cinq ajouts : variantes de codes sensibles à la casse, plus les trois tests de limites de lecture. | Aucun |
| `ProgressionPlayerProfileTest` | 28 | 40 | Douze ajouts : codec strict, migration schéma 1/2, isolation des modes par profil, provenance des observations, règles d'éligibilité des stocks et inventaire manuel Forticlad. | Aucun |

Aucun nom de test de GitHub 1 n'est absent de la cible dans ces cinq fichiers. Ce constat est une comparaison de présence et de noms, pas une preuve que chaque corps/assertion est identique : les fichiers dont les blobs diffèrent restent à comparer ligne par ligne. Correction importante du relevé précédent : `ResearchPlannerTest` compte 4 tests GitHub 1 et 10 dans la cible, et non 7/21. Les trois autres paires strictement identiques déjà relevées restent confirmées. Aucun test n'a été exécuté.


## RobotIdentity / RobotProfileMerge — rapprochement fonctionnel (lot E)

Lecture des anciens fichiers GitHub 1 `RobotIdentityTest` et `RobotProfileMergeTest`, puis du modèle cible `GameModels.kt` et de `RobotRecordMergeTest` :

- Identités canoniques Hercules Alpha/α et alias traduit Phantom Cat/Chat Fantôme : déjà prises en charge par `canonicalRobotIdentity` et les tests de fusion existants.
- Casse, espaces, ponctuation et normalisation Unicode : trois tests supplémentaires ont été ajoutés dans `RobotRecordMergeTest` pour la normalisation accent/casse/ponctuation, la séparation Valiant/Scorpio et la conservation de deux noms inconnus distincts.
- Préservation des valeurs fiables, remplissage des champs absents, rejet d'une capture incertaine et préservation des compétences : couverts par les tests de fusion actuels.
- Différence structurelle non portée : l'ancien modèle avait un ID stable par robot, une source, une incertitude par champ et un URI de portrait choisi par l'utilisateur. Le modèle cible `RobotRecord` n'expose que le nom, niveau, puissance, rareté, compétences et incertitude globale. Les anciens tests de portrait, d'isolation de snapshots par URI, de suppression par ID et d'incertitude par champ ne peuvent donc pas être déclarés équivalents. Le catalogue `RobotPortraitMatcher` n'est pas une preuve de conservation d'un portrait personnel.
- Le contrat historique `findRobotIdentityMatch(..., excludingId)` n'a pas d'équivalent direct : la fusion cible ne fait pas de recherche interactive ni d'exclusion d'un élément en cours d'édition. Ne pas réintroduire cette API sans écran/flux qui en a besoin.

**Décision :** conserver le modèle cible léger tant qu'aucune fonctionnalité de portrait personnel/édition par ID n'est demandée ; garder ces anciens comportements dans la liste des fonctions volontairement non portées, et ne pas prétendre que le portrait ou la provenance par champ ont été migrés. Les trois nouveaux tests renforcent uniquement les invariants d'identité effectivement supportés. Ils sont écrits mais non exécutés.


## RobotOcrBoundaryTest — réconciliation OCR robots (lot F, 12/12/2026)

Source historique : GitHub 1 `audit/ameliorations-android`, fichier `android/app/src/test/java/com/landsofjail/assistant/ocr/RobotOcrBoundaryTest.kt` (31 méthodes `@Test`). Cible : `android/rebuild-from-main`, `LandsOfJailOcrParser.kt`, `ScreenRecognitionEngine.kt`, `GameModels.kt`, `RobotRecordMergeTest.kt`, `RobotPortraitMatcherTest.kt`, `ScreenRecognitionEngineTest.kt`.

**Écart fonctionnel majeur confirmé :** le parseur cible `parseLocalOcrText` retourne puissance, ressources, héros et catégorie ; son modèle `LocalOcrExtraction` ne contient aucun champ robots. La recherche dans le dépôt cible ne révèle pas de fonction locale qui transforme les lignes OCR en fiches `RobotRecord`. Le classificateur sait reconnaître une catégorie « robots », mais cela ne signifie pas qu'il extrait les fiches. Les tests de fusion de robots (10 méthodes) ne testent pas l'extraction OCR.

| Groupe des 31 tests historiques | État cible vérifié | Décision |
|---|---|---|
| Rareté, niveau, puissance par fiche et absence d'emprunt entre deux cartes (tests 1–4) | Aucun extracteur local de fiche robot dans `LocalOcrExtraction`. | Manquant ; réécrire pour le modèle cible avant de prétendre à l'extraction hors ligne. |
| Parcours du catalogue, Valiant/Scorpio, alias et identité canonique (tests 5–6, 12–17, 23–24) | L'identité canonique et la fusion sont partiellement couvertes par `RobotRecordMergeTest` ; le catalogue OCR historique n'est pas démontré. | Couverture partielle ; garder les tests de fusion existants et séparer identité du parsing. |
| Libellés et valeurs localisés de rareté/niveau/puissance, bonus et compétences (tests 7–11, 25–29) | Aucun parsing local robot cible ; les tests OCR généraux/routage ne vérifient pas ces champs. | Manquant, y compris russe/cyrillique. Ajouter fixtures multilingues et valeurs attendues. |
| Anti-fuite vers la carte suivante, les bâtiments et titres coupés sur 2/3 lignes (tests 18–20, 30–31) | Aucun découpage de fiches robots dans le parseur cible. | Manquant et prioritaire : définir les frontières de cartes avant d'extraire des valeurs. |
| Layouts réels, badge puissance et combinaisons de bonus/skills (tests 21–22, 26–27) | Pas de contrat d'extraction équivalent dans la cible. | À réécrire après définition du parseur de fiches ; conserver le refus des données non vérifiées. |

**Décision :** ne pas recopier le vieux parseur directement : il dépend de l'ancien modèle (`bonus`, compétences en texte, catalogue et source OCR) incompatible avec `RobotRecord` actuel. En revanche, la capacité d'extraire localement les fiches robots est absente et constitue une vraie lacune fonctionnelle si le mode hors ligne doit inclure les robots. Ajouter un sous-chantier P3.4/P3.6 : concevoir un extracteur par frontières de cartes, produire `RobotRecord` avec incertitude prudente, et porter les 31 scénarios vers le nouveau modèle. Aucun code de production modifié dans ce lot ; aucun test exécuté, aucun build/APK/Actions lancé.


## RussianBuildingAbbreviationOcrTest — niveaux russes abrégés (lot G, 12/12/2026)

Source historique : GitHub 1 `audit/ameliorations-android`, `RussianBuildingAbbreviationOcrTest.kt` (4 méthodes, 12 cas de bâtiments). Cible relue : `LandsOfJailOcrParser.kt` et son `LocalOcrExtraction`.

Constat : les tests historiques exigent la séparation du niveau QG/Bureau du directeur et des bâtiments, ainsi que l'extraction de `Ур.` pour cuisine, laboratoire Forticlad, entrepôt, caserne, infirmerie, centre de commandement, porte, centre robots, cour, cellule, communications et usine. Le parseur cible ne retourne pas de collection `buildingLevels`; son modèle `LocalOcrExtraction` ne contient que puissance, ressources, héros et éléments incertains. Son regex QG ne reconnaît pas le libellé russe « Офис начальника » ni le marqueur russe « Ур. ». Les tests de classification de catégories ne prouvent pas l'extraction des niveaux.

**Décision :** écart fonctionnel confirmé, distinct du chantier OCR robots. Ajouter un extracteur de niveaux de bâtiments localisé qui distingue explicitement niveau QG et niveaux individuels, puis réécrire les quatre tests historiques contre le contrat actuel. Ne pas considérer le routage russe ou Tesseract embarqué comme preuve de parsing russe. Aucun code modifié et aucun test exécuté dans ce lot.


## RobotProfileSnapshotTest — persistance par profil (lot H, 12/12/2026)

Source historique GitHub 1 : `RobotProfileSnapshotTest.kt`, 5 tests. Ils vérifient : isolation du round-trip JSON de robots entre deux profils, conservation de l'ID stable, source OCR/manuelle, incertitude par champ et horodatage, alias canonique, noms inconnus distincts, recherche d'un robot par alias avec exclusion de l'élément édité.

La cible `RobotRecord` relue dans `GameModels.kt` contient seulement nom, niveau, puissance, rareté, compétences, incertitude globale et raison. Elle n'a ni ID, ni source, ni liste `champsIncertains`, ni `updatedAtIso`. `RobotRecordMergeTest` couvre dix tests de fusion/identité, mais ne couvre pas la sérialisation indépendante de snapshots robots ni la provenance. Les modèles et tests actuels ne permettent donc pas de déclarer ces cinq tests équivalents. Les trois invariants d'alias/noms distincts ont des équivalents partiels ; l'isolation JSON par profil et la conservation des métadonnées n'en ont pas.

**Décision :** conserver explicitement la non-portabilité de l'ID/source/incertitude par champ si le produit cible ne veut pas ces fonctions ; sinon faire évoluer le modèle avec migration rétrocompatible avant de porter les tests. Ne pas ajouter des champs isolément sans décider de leur rôle dans fusion, export ZIP et cloud. Aucun code modifié, aucun test exécuté.


## LandsOfJailOcrParserTest — inventaire historique (lot I, 12/12/2026)

Source historique GitHub 1 : `LandsOfJailOcrParserTest.kt`, 188 tests. Répartition thématique indicative par nom de méthode (catégories qui se chevauchent) : 47 puissance/HUD, 54 ressources, 14 héros, 20 robots, 58 bâtiments/niveaux, 32 classification/écrans, 17 parsing numérique. La cible actuelle n'a pas de fichier de test portant ce chemin ; elle a des suites séparées (`OcrCategoryRoutingTest`, `OcrLanguageRoutingTest`, `OcrNumericParsingTest`, `ScreenRecognitionEngineTest`, `RobotRecordMergeTest`).

L'ancien contrat de parseur accepte des boîtes OCR/coordonnées, des matches visuels robots, et retourne notamment des niveaux de bâtiments et fiches robots. Le parseur cible relu dans `LandsOfJailOcrParser.kt` retourne puissance, ressources, héros, incertitudes et catégorie ; il n'expose ni paramètres de géométrie/boîtes, ni `buildingLevels`, ni liste de robots dans `LocalOcrExtraction`. Les suites actuelles de routage/catégorie/nombres ne prouvent pas l'équivalence fonctionnelle de ces 188 scénarios. Des recouvrements existent sur les nombres, la classification, certaines langues et l'identité/fusion robots, mais l'anti-confusion géométrique HUD/bâtiments, niveaux par panneaux, et extraction détaillée des robots restent absents du contrat cible examiné.

**Décision :** ne pas copier ce fichier historique en bloc : son API est incompatible. Construire une matrice de portage des 188 tests vers les nouveaux contrats, conserver les scénarios utiles (en particulier non-invention, anti-fuite, coordonnées et séparation des panneaux), puis ajouter les tests manquants dans les suites spécialisées. Le comptage par thème est indicatif et ne doit pas être additionné. Aucun test exécuté ; comparaison assertion par assertion non terminée.


## Comparaison assertion par assertion — GiftCodeRepositoryTest et ProgressionPlayerProfileTest

### GiftCodeRepositoryTest (21 méthodes GitHub 1, 23 GitHub 2, 26 cible)

Les 21 noms historiques GitHub 1 sont présents dans GitHub 2 et dans la cible ; les deux méthodes apparues dans GitHub 2 autour des codes différant uniquement par la casse sont également présentes dans la cible. La cible ajoute trois tests de limites du lecteur de source (taille exacte acceptée, dépassement refusé, limite non positive refusée).

La comparaison des corps des méthodes communes a été reprise sur les trois versions, notamment alreadyUsedIsPlayerStatePreservedWithoutChangingSourceValidity : les assertions historiques sur ALREADY_USED, la conservation de COMMUNITY_LISTED et la remise à zéro du seul état joueur sont conservées. Aucune méthode historique ne manque dans la cible. Les trois tests supplémentaires sont propres à la protection des limites d'entrée.

### ProgressionPlayerProfileTest (28 méthodes GitHub 1, 40 GitHub 2 et cible)

Les 28 noms de méthodes historiques sont tous présents dans GitHub 2 et dans la cible ; les 12 tests ajoutés dans GitHub 2 pour migration de schéma, modes de calcul et provenance sont également présents dans la cible. Aucun nom de test historique n'a disparu.

27 méthodes communes conservent leurs corps/assertions. Une méthode, codecRoundTripsObjectivesLevelsAndConfirmedStocks, a été renforcée dans la cible : au lieu de comparer uniquement le profil restauré à l'objet initial, elle vérifie la migration des anciens niveaux/stocks en observations de provenance (progression:level:warden_office et progression:stock:wood), puis conserve les assertions sur objectif primaire, niveau confirmé, stock confirmé et rejet des valeurs non confirmées. Cette différence est une extension de couverture, pas une régression de test.

**Portée de cette comparaison :** comparaison des noms et corps des méthodes de test, pas exécution du code ni preuve de réussite à l'exécution. Ces deux paires sont désormais clôturées au niveau de la comparaison statique assertionnelle. Les 29 chemins historiques sans équivalent de chemin exact et les autres paires de tests restent à traiter.

## Adoption ZIP — audit du chemin de preuve et des verrous

Le chemin d'export prend BackupStorageCoordinator.withExclusive, encode le snapshot complet et calcule les checksums SHA-256 des entrées. Après écriture dans le document SAF, il relit le ZIP et compare le digest de l'archive relue à celui de l'archive préparée. Le Report retourné expose désormais le SHA-256 de l'archive relue ainsi que les empreintes des snapshots de profils ; son constructeur est interne. fingerprintProfile() centralise la sérialisation canonique (encodeDefaults=true). verifyExportedArchive(context, uri, expectedSha256) permet de relire le document SAF à nouveau au moment d'une confirmation et de refuser un fichier modifié, illisible ou trop volumineux.

**Limite précise :** la preuve est maintenant disponible dans la couche archive, mais aucune interface ne la consomme encore pour l'adoption explicite. Le dialogue de confirmation, la comparaison du profil courant et l'écriture atomique du marqueur de propriété restent à implémenter. Il serait incorrect de fabriquer backupVerified=true à partir du seul retour du sélecteur de fichier.

**Séquence exigée :** preuve d'export produite uniquement après relecture SAF réussie ; preuve liée à l'ID et au snapshot canonique du profil ; confirmation explicite ; sous le verrou exclusif, relecture de session, ownership et snapshot ; refus si l'un a changé ; écriture du marqueur et des données dans un seul commit contrôlé ; invalidation des autosaves pendants. Ajouter des tests de mutation après export, archive altérée, erreur SAF, session changée, ownership d'un autre compte, double confirmation et échec du commit. L'export actuel porte sur tous les profils : l'API de preuve devra identifier le profil cible et vérifier qu'il figure exactement dans profiles.json.

**État :** audit statique du contrat terminé ; aucun code modifié, aucun test exécuté, aucun build/APK/Actions lancé.

## Cartographie des tests historiques sans chemin cible exact — lot J (12/12/2026)

Le nouvel inventaire des branches historiques confirme 29 chemins uniques sans fichier cible au même chemin : 28 dans l'union des branches GitHub 1/GitHub 2 principales et un fichier supplémentaire sur la branche alternative GitHub 2, AccountBackupArchiveTest. L'absence de chemin identique ne signifie pas automatiquement absence de fonction ; quatre paires supplémentaires ont été rapprochées par domaine.

| Test historique | Cible candidate | Couverture observée | Décision |
|---|---|---|---|
| ForticladCatalogTest (8 tests) | ForticladCostCatalogTest (2 tests) | La cible vérifie les dix coûts par bâtiment et les valeurs FC9/FC10 du catalogue révisé. L'historique couvre aussi les coûts FC30→31, les sources communautaires, les coûts intermédiaires, le palier niveau 6, les nouvelles lignes médicales/laboratoire, l'inventaire et les entrées invalides. | Correspondance partielle : les deux tests cibles ne démontrent pas les six autres groupes historiques. Construire une matrice assertions/cas par bâtiment et préserver les règles de calcul/inventaire si toujours exposées. |
| RobotIdentityTest (5 tests) | RobotRecordMergeTest (10 tests) | Les alias connus, la normalisation et la distinction Valiant/Scorpio ont des équivalents. Le test historique de recherche d'identité avec exclusion du robot en cours d'édition n'a pas d'équivalent explicite dans les dix méthodes cibles. | Identité/fusion partiellement couverte ; ne pas assimiler le test de fusion à la recherche d'un élément en cours d'édition. |
| RobotProfileMergeTest (11 tests) | RobotRecordMergeTest (10 tests) | La cible couvre les valeurs manuelles fiables, les valeurs OCR incertaines, le complément des champs, les alias et l'identité. Les tests historiques sur portrait URI, round-trip JSON, isolation entre profils, suppression par ID et anti-transfert de portrait n'ont pas d'équivalent dans le modèle RobotRecord cible. | Écart de modèle confirmé pour les portraits et opérations par ID ; voir aussi RobotProfileSnapshotTest lot H. Ne pas porter les tests de portrait sans faire évoluer explicitement le modèle et les sauvegardes. |
| UsageStatsDetectorTest (10 tests) | UsageForegroundEventStateTest (4 tests) | La cible couvre la réduction d'événements et la transition premier plan/arrière-plan, y compris ordre temporel et changements entre applications. L'historique vérifie aussi l'écran verrouillé, l'interactivité, keyguard, événements désordonnés et l'API détecteur elle-même. | Couverture partielle : le reducer pur n'est pas un substitut à des tests d'intégration de UsageStatsDetector et des états écran/verrouillage. Les scénarios Android restent à porter dans la campagne instrumentée ou via Robolectric selon faisabilité. |

**Bilan du lot J :** quatre chemins historiques supplémentaires ont une cible candidate identifiée ; aucun n'est déclaré intégralement équivalent. Les écarts de portrait robot, exclusion de l'élément édité, cas Forticlad détaillés et intégration UsageStats restent inscrits dans la matrice. Aucun code de production modifié ; aucun test exécuté, build/APK/Actions non lancés.


## Réconciliation par domaine des lots K–M (12/12/2026)

### Lot K — identité et sauvegarde des profils locaux

Sources GitHub 2 `LocalProfileOwnershipPolicyTest` (9 tests) et `LocalProfileBackupTest` (5 tests). Cibles examinées : `ProfileOwnershipRegistryTest` (12), `ProfileOwnershipStoreTest` (9), `PlayerProfileBackupArchiveTest` (42).

- Les neuf règles d'ownership ont des équivalents de politique dans le registre cible : absence de marqueur, profil invité, compte canonique, UUID en majuscules, marqueur mal formé, synchronisation limitée au même compte et refus des sessions absentes/invalides. Les noms et l'API ont changé ; ce n'est pas une identité de fichier ni une comparaison byte-à-byte.
- Les cinq anciens tests de sauvegarde d'enveloppe (payload exact/ordre, compte destinataire, altération, IDs dupliqués, sauvegarde vide ou propriétaire invalide) ne disposent pas d'un port un-pour-un dans `ProfileOwnershipStoreTest`. Le ZIP cible vérifie désormais intégrité, IDs et limites, et le registre vérifie adoption et propriété, mais la notion historique d'enveloppe liée à un compte n'est pas démontrée équivalente à la sauvegarde ZIP complète.
- Décision : la politique d'ownership est fonctionnellement reprise au niveau du registre ; conserver un test d'intégration spécifique de preuve ZIP + profil + compte lors de la future adoption UI. Ne pas déclarer la vieille enveloppe JSON comme format compatible avec le ZIP.

### Lot L — migration, namespaces et transitions de workspace

Sources GitHub 2 : `WorkspaceMigrationPolicyTest` (22), `WorkspaceStorageNamespaceTest` (8), `WorkspaceTransitionStateTest` (9). Cibles examinées : `ProfileOwnershipRegistryTest`, `ProfileOwnershipStoreTest`, `BackupStorageCoordinatorTest`, `LegacyProfileMigrationTest` et `CloudProfileBatchIdentityTest`.

- La politique de migration historique whiteliste les clés, préserve les types, scope les clés au propriétaire, exige autorisation/backup/confirmation/empreinte inchangée, refuse la propriété d'un autre compte et la destination déjà remplie, conserve la source et rejette les propriétaires/UUID invalides. Le code cible a une migration de préférences historiques vers `player_profiles_v1` et une protection anti-réimport après ZIP ; ses tests vérifient les conflits de données et la conservation des données existantes. En revanche, il n'existe pas de cible portant le contrat pur complet `WorkspaceMigrationPolicy` : la matrice des 22 décisions historiques n'est pas intégralement prouvée.
- Les namespaces historiques créaient des fichiers de préférences distincts par compte, profil et type de magasin. La cible actuelle utilise plusieurs profils applicatifs dans les préférences et sépare certaines données auxiliaires, mais aucun équivalent strict du générateur de noms de fichiers `WorkspaceStorageNamespace` n'a été démontré. Les tests de migration et de restauration ne remplacent pas les huit tests de collision/namespace.
- Les transitions historiques cachaient le workspace précédent jusqu'au chargement du nouveau, rejetaient les complétions obsolètes et invalidaient les leases de synchronisation. La cible a un garde-fou de batch cloud contre le changement de compte entre deux uploads et des contrôles de session lors des restaurations, mais pas de machine d'état équivalente testée couvrant les neuf scénarios.
- Décision : ne pas copier mécaniquement les anciens tests : leur modèle multi-namespace par compte diffère du modèle cible multi-profils. Ajouter une spécification d'intégration unique couvrant changement de compte pendant upload/restauration, visibilité des données, invalidation des autosaves et absence de mélange entre profils ; décider explicitement si la séparation par compte doit être étendue à tous les magasins auxiliaires.

### Lot M — résolution des observations et historique idempotent

Sources GitHub 2 : `CalculatorDataResolverTest` (10) et `IdempotentHistoryTest` (4). Cibles examinées : `ProgressionPlayerProfileTest` (40), `BackupStorageCoordinatorTest` (5), `CaptureAnalysisQueueStoreTest` et `RoutineStateRecoveryTest` (5).

- Les dix tests du résolveur couvrent modes manuel/automatique/mixte, priorité des corrections, conflits à timestamp égal, reset sans suppression de l'historique et indépendance des clés par profil. La cible expose les trois modes dans `ProgressionPlayerProfile` et les tests cibles couvrent observations, modes, provenance et stocks confirmés ; la couverture est désormais présente dans le fichier progression, mais le contrat générique de résolution par clé de l'ancien `CalculatorDataResolver` n'est pas strictement conservé.
- Les quatre tests d'historique vérifient remplacement par ID, préfixage, déduplication et limite après remplacement. Le modèle cible des files d'analyse/routines a des tests de récupération/quarantaine, mais cela ne démontre pas à lui seul l'idempotence de toutes les collections métier par identifiant.
- Décision : modes et provenance de progression couverts par la cible ; garder un test transversal de rejeu/déduplication par ID pour les analyses, événements et journaux avant de clore l'équivalence idempotente.

**Résultat des lots K–M :** 64 méthodes historiques examinées (9 + 5 + 22 + 8 + 9 + 10 + 4). Plusieurs invariants sont couverts par la nouvelle architecture, mais migration/workspace namespaces/transitions et idempotence générique restent des écarts ouverts. Aucune exécution de test n'a été faite ; conclusions fondées sur lecture statique des contrats et suites présentes.


## Lots N–O — localisation, événements et mise à jour des profils (12/12/2026)

### Lot N — langues, libellés dynamiques et capture localisée

Sources historiques GitHub 1 : AppLanguageTest (6), LegacyUiTranslationDictionaryTest (15), LocalizedPowerFormattingTest (14), ProgressionCoachLocalizationTest (10), SecondaryDynamicLocalizationTest (3), ItalianCaptureLocalizationTest (4), ServiceLocalizationTest (3). Cibles examinées : OcrLanguageRoutingTest (4), AllianceVerificationTimestampTest (3), ProgressionCoachTest (14), ResearchPlannerTest (10), OcrCategoryRoutingTest (4).

- Le routage OCR cible démontre chinois/russe et normalisation du code langue, mais ne couvre pas à lui seul la traduction UI dynamique de toutes les langues historiques.
- La cible ProgressionCoachTest couvre les coûts et alias de ressources en russe, chinois, japonais et coréen, mais n'est pas un remplacement des tests historiques de dictionnaire UI, des fragments dynamiques et de la mise en forme puissance italienne/russe.
- AllianceVerificationTimestampTest vérifie locale et fuseau d'un horodatage serveur, mais ne remplace pas les tests de traduction des annonces, écrans de capture et textes de service.
- Décision : la localisation métier de progression est partiellement démontrée ; la couverture UI multilingue et les fragments dynamiques restent à réconcilier par inventaire de clés/langues et tests de rendu. Ne pas considérer le routage OCR comme une preuve de traduction de l'interface.

### Lot O — stratégie événementielle, héros et sécurité alliance

Sources historiques GitHub 1 : EventStrategyGuidanceTest (22), HeroProfileUpdateTest (11), AllianceAnnouncementSecurityTest (3), ResourceNameMatcherTest (8), GameModelsConfirmedValuesTest (3). Cibles examinées : ProgressionCoachTest, ResearchPlannerTest, CloudProfilePayloadValidatorTest (4), AlliancePushVisibilityTest (4), ProgressionPlayerProfileTest.

- Les 22 tests de stratégie Trial Cage historiques couvrent les effets de dégâts directs confirmés, les exclusions de bonus défensifs/conditionnels/non prouvés, les rôles ADA/EDWIN et la localisation française. Les suites cibles examinées portent principalement sur calcul progression/recherche et routage OCR ; aucune suite actuelle n'a été identifiée qui démontre l'équivalence de cette matrice de compétences et de preuves Trial Cage. Écart de couverture à garder prioritaire pour le coach de saison.
- Les 11 tests de mise à jour héros vérifient l'édition par identité stable, la conservation des autres héros homonymes, l'incertitude par champ et les compétences catégorisées. Les tests de profil progression et la validation cloud ne prouvent pas ces invariants de fusion du roster héros. À relier à une future suite de fusion/mise à jour des héros, sans copier l'ancien modèle à l'aveugle.
- Les trois tests historiques de sécurité des annonces distinguent les permissions d'officier, l'audience alliance déterminée côté serveur et l'UI annonce/inbox. AlliancePushVisibilityTest cible couvre connexion, permission de notification et corps du message ; le code Edge limite aussi les destinataires aux membres encore actifs. Il s'agit d'une couverture complémentaire, mais les trois assertions UI/RLS historiques ne sont pas toutes représentées par les quatre tests Android.
- Les huit tests de noms de ressources et les trois tests de valeurs confirmées ont des équivalents partiels dans ProgressionPlayerProfileTest et ProgressionCoachTest : alias localisés, conflits d'alias, valeurs confirmées vs incertaines, absence de promotion d'une observation incertaine. Revoir les cas de matcher isolé et les cas UI avant clôture.
- Décision : sécurité serveur des destinataires renforcée, visibilité push partiellement testée ; stratégie Trial Cage, fusion héros et parité complète des ressources restent ouvertes.

**Résultat des lots N–O :** 99 méthodes historiques examinées (55 localisation/capture/service + 47 stratégie/héros/sécurité/ressources/valeurs confirmées ; catégories de tests distinctes, comptage indicatif). Les suites cibles actuelles apportent des couvertures partielles, mais les fonctions UI multilingues, Trial Cage et mise à jour des héros ne sont pas déclarées équivalentes. Aucun test exécuté.


## Lot P — branche alternative et archive de compte (12/12/2026)

Source GitHub 2 branche alternative audit/amelioraciones-android : AccountBackupArchiveTest (8 tests). Cible : PlayerProfileBackupArchiveTest (42 tests), BackupStorageCoordinatorTest et le flux d'import ZIP actuel.

| Scénario historique | Couverture cible | Conclusion |
|---|---|---|
| Round-trip des données de compte et routine sans secrets appareil | ZIP restaure profils/routine et filtre les clés sensibles | Couverture fonctionnelle présente, modèle cible désormais centré sur profils. |
| Images historiques et captures en attente | Export/import des images référencées, refus si image manquante, restauration de file et nettoyage des images non référencées | Couverture largement reprise ; vérifier les scénarios de captures en attente dans la suite queue dédiée. |
| Routine en pause/personnalisée | Test dédié du timer de routine personnalisé et en pause | Équivalent cible identifié. |
| Capture référencée manquante | Export refuse l'image référencée indisponible avant de remplacer les données | Équivalent cible identifié. |
| Capture inaccessible à l'export | Même refus explicite dans PlayerProfileBackupArchiveTest | Équivalent cible identifié. |
| ZIP invalide sans changement des préférences | Import refuse l'archive invalide sans remplacer les profils | Équivalent cible identifié. |
| Payload modifié rejeté par checksum | Test dédié de payload ZIP modifié | Équivalent cible identifié. |
| Journal de reprise d'import interrompu restaurant deux fichiers de préférences avant usage | L'import cible prend un snapshot transactionnel et rollback sur erreur dans le processus, mais aucun journal persistant de reprise après arrêt brutal n'a été identifié dans les fichiers et tests consultés. | Écart ouvert : test de crash/reprise multi-fichiers nécessaire si le modèle actuel conserve plusieurs magasins. |

**Décision :** sept groupes de scénarios ont une couverture cible identifiable, avec changement de modèle compte→profils ; le journal de reprise après arrêt brutal n'est pas démontré. Ajouter une simulation d'interruption entre écritures et relance du processus, ou documenter explicitement pourquoi un seul commit atomique SharedPreferences rend ce journal inutile pour le périmètre actuel. Aucun test exécuté.


## Lot Q — valeurs confirmées et alias de ressources (12/12/2026)

Sources historiques GitHub 1 : GameModelsConfirmedValuesTest (3) et ResourceNameMatcherTest (8). Cibles : ProgressionPlayerProfileTest (40), ProgressionCoachTest (14), OcrNumericParsingTest et les modèles ResourceRecord/ProgressionPlayerProfile.

- Les trois invariants de valeurs confirmées sont présents dans le nouveau modèle : un niveau QG incertain n'est pas une progression confirmée ; une quantité incertaine ne remplace pas un stock confirmé ; les doublons d'alias sont résolus uniquement si les quantités confirmées concordent. Les tests cibles couvrent explicitement observations confirmées/incertaines, conflits au même timestamp, alias localisés et absence de promotion automatique. Équivalence métier considérée couverte dans le nouveau contrat, sous réserve d'exécution.
- Le test historique des noms de ressources couvre huit langues et libellés composites. Le modèle cible normalise les six familles principales et les alias russe/chinois/localisés ; les tests progression confirment les alias et les conflits de stocks. La suite actuelle ne contient cependant pas de test isolé équivalent aux faux positifs historiques Seafood→food et Wooden→wood, ni une table complète de chaque alias de l'ancien matcher.
- Les scénarios de fusion d'une lecture OCR fiable/ incertaine sont partiellement couverts par les observations et règles de fusion de stocks dans ProgressionPlayerProfileTest. Les anciens types ResourceRecord et fonctions de fusion ne sont pas repris à l'identique.
- Décision : fermer les trois assertions de valeurs confirmées au niveau du nouveau modèle ; conserver un petit sous-lot de tests anti-faux-positifs (Seafood, Wooden, libellés inconnus) et un inventaire de toutes les langues supportées avant de fermer définitivement le matcher de ressources. Aucun test exécuté.


## Lot R — revue du code héros et Trial Cage (12/12/2026)

### Héros : défaut concret corrigé

La revue de HeroesScreen a révélé que l'édition appelait le parent avec le seul nom du héros, puis que LandsOfJailApp remplaçait toutes les entrées dont le nom était identique. Cela contredisait le scénario historique HeroProfileUpdateTest qui exige qu'éditer un héros ne modifie pas les autres héros homonymes.

Correction sur android/rebuild-from-main :
- la liste associe désormais chaque héros à son index de roster ;
- le dialogue conserve l'index sélectionné et l'objet original attendu ;
- updateHeroAtIndex ne remplace que cet index et refuse si la ligne a changé pendant que le dialogue était ouvert ;
- le parent n'utilise plus un remplacement global par nom.
Trois tests statiques ajoutés : deux héros homonymes, snapshot périmé, index invalide. Ils sont écrits mais non exécutés. Cela corrige précisément le scénario de mise à jour par homonyme ; les autres scénarios historiques (compétences incertaines, champs manquants et catégories) restent à comparer/porter.

### Trial Cage : distinction entre conseil statique et calcul de score

Le modèle GameModels contient AdviceMode.TRIAL_CAGE et un brief statique par langue. Ce texte conseille de prioriser les dégâts et distingue certains rôles, mais la recherche du code cible ne révèle pas de moteur local qui calcule le score des héros/participants à partir de preuves de compétences et de dégâts. Les 22 tests historiques EventStrategyGuidanceTest attendent précisément un moteur qui distingue dégâts directs confirmés, bonus défensifs, effets conditionnels, létalité et provenance des compétences. La simple présence du mode et de son texte d'aide n'est donc pas équivalente à l'ancien moteur de stratégie.

**Décision :** garder le moteur de score Trial Cage comme écart fonctionnel prioritaire (ou documenter clairement que le produit ne propose plus ce calcul). Ne pas afficher un score calculé à partir du brief statique. Aucun test exécuté et aucun build lancé.


## Lot S — faux positifs des alias de ressources

Les deux cas historiques anti-faux-positifs Seafood→food et Wooden→wood ont été portés vers le contrat cible canonicalProgressionResourceId. Le nouveau test canonicalResourceIdsDoNotMatchSimilarButUnknownNames vérifie que ces libellés restent distincts des ressources connues tout en conservant les correspondances Food→food, Wood→wood et Diamants→diamonds. Test ajouté, non exécuté. Le sous-lot anti-faux-positifs est donc couvert statiquement ; l'exécution reste réservée à la campagne finale.


## Lot T — sélection Forticlad et détecteur UsageStats (12/12/2026)

### ForticladSelectionTest (5 tests)

La suite historique vérifie la sélection du niveau courant, la conservation d'une cible encore valide, le déplacement de cible lorsqu'elle devient invalide, les bornes du niveau courant/cible et les étapes complétées (0–4). La cible n'a plus de fichier/helper ForticladSelection : la logique est intégrée à ResourcesScreen. Le code courant borne le niveau de 0 à 10, la cible entre niveau courant + 1 et 10 (sauf niveau max), et les étapes complétées entre 0 et 4. Le comportement est proche, mais le modèle cible accepte explicitement le niveau courant 10, contrairement à l'ancien helper qui plafonnait à 9.

**Décision :** ne pas réintroduire l'ancien helper sans vérifier le sens métier du niveau 10 dans le nouveau catalogue à dix paliers. Ajouter des tests de logique pure pour les bornes actuelles (0–10), la cible, et les étapes, ou des tests UI Compose si l'on garde la logique dans l'écran. Écart de couverture de test, pas défaut fonctionnel confirmé.

### UsageStatsDetectorTest (10 tests)

La cible n'a plus de classe UsageStatsDetector isolée ; GameForegroundMonitorService consulte UsageStatsManager et transforme les événements via UsageForegroundEventState. Les quatre tests du reducer couvrent l'ordre temporel, les transitions entre applications et la reprise au premier plan. Ils ne couvrent pas les états Android d'écran verrouillé/non interactif, les événements pause/resume du vrai UsageStatsManager, les permissions révoquées ni la durée de polling. Ces cas figurent déjà dans la campagne finale Android/Robolectric/instrumentée et ne doivent pas être considérés comme exécutés.

**Décision :** la logique pure de transition est couverte partiellement ; les dix anciens scénarios ne sont pas équivalents aux quatre tests reducer. Garder les tests d'intégration API 26/33/34/35, écran verrouillé, keyguard, révocation Usage Access et cycle de vie service dans la campagne finale. Aucun test exécuté.



## Lot U — adoption de profil legacy sous preuve ZIP (12/12/2026)

Le socle d'adoption est maintenant implémenté dans `ProfileOwnershipAdoption` :
- verrou exclusif autour de la relecture session/ownership/profil et de la transaction ;
- session fournie par un callback appelé à l'intérieur du verrou ;
- relecture SAF et comparaison du digest SHA-256 exact ;
- empreinte canonique du profil courant comparée à celle du rapport d'export ;
- refus de l'absence de confirmation, d'une session absente, d'un profil absent/modifié ou d'une archive altérée ;
- commit durable du seul registre d'ownership après acceptation, sans réaffecter un profil déjà possédé par un autre compte.

Tests Robolectric ajoutés pour succès, archive altérée, profil modifié, absence de confirmation et session absente. La suite n'a pas été exécutée.

**Écart restant :** l'écran Compose n'enchaîne pas encore export → conservation du rapport/URI → confirmation explicite → appel du service. Le mécanisme de sécurité existe, mais l'adoption reste indisponible depuis l'interface. Pas de tests/build/Actions.


## Lot V — Forticlad, règles de bornes extraites et testables

La normalisation auparavant inline dans `ResourcesScreen` est centralisée dans `normalizeForticladBuildingProgress` et appelée par le calculateur de coûts. Règles explicites : niveau 0–10, étapes 0–4, cible de niveau courant + 1 à 10, et niveau 10 sans progression restante. Quatre tests de frontières ont été ajoutés. Ils ne sont pas exécutés ; aucune validation UI/Compose ni build n'est revendiquée.


## Lot W — parcours Compose d'adoption raccordé

Le menu de sauvegarde expose maintenant l'adoption du profil actif. L'utilisateur choisit l'emplacement du ZIP, l'application conserve l'URI et le rapport contenant le digest d'archive et l'empreinte du profil, puis demande une confirmation distincte. La transaction de lot U est appelée avec la session relue au moment de l'action. Le profil et l'archive sont revalidés sous verrou ; l'annulation, une session absente, un fichier modifié ou un profil modifié bloquent l'action. Les autosaves sont suspendus durant la transaction.

Le message de succès indique seulement que la synchronisation cloud est autorisée par le marqueur local ; aucun upload cloud n'est déclenché par cette action. Les tests UI/automatiques et le build ne sont pas exécutés.


## Lot X — OCR, anti-faux positif sur la puissance

Rapprochement de la suite historique `LandsOfJailOcrParserTest` (188 tests) : l'API actuelle n'expose plus les boîtes géométriques ni les niveaux de bâtiments/robots détaillés ; aucun port global n'est justifié. En revanche, un risque concret restait : le fallback top-HUD pouvait promouvoir un compteur d'éliminations ou une quantité de ressource en puissance. Il est maintenant neutralisé quand une ressource nommée ou un libellé d'éliminations est reconnu. Une puissance explicitement étiquetée reste analysée ; un nombre isolé reste incertain. Quatre tests de régression ajoutés, non exécutés.

Les tests historiques portant sur les géométries, les colonnes statistiques, les niveaux de bâtiments, les robots détaillés et l'association de plusieurs panneaux restent ouverts et doivent être portés sur un modèle de données adapté, sans copier l'ancien parser.


## Lot Y — OCR russe du QG

Port partiel et compatible du chantier historique `RussianBuildingAbbreviationOcrTest` : le parser reconnaît maintenant `Мощь` comme libellé de puissance et `Офис начальника` avec `Ур.` pour rattacher le niveau du QG, dans les deux ordres d'affichage. Trois tests couvrent les deux dispositions et l'absence de confusion avec un autre bâtiment. L'ancien modèle `buildingLevels` n'existe pas dans la cible : les niveaux de cuisine, entrepôt, caserne, etc. restent non extraits plutôt que d'être rattachés au QG. Tests non exécutés.


## Lot Z — adoption de profil : course de changement de compte neutralisée statiquement

La revue de l'intégration UI a révélé que relire `currentSession()` à l'intérieur du verrou de stockage ne sérialisait pas cette lecture avec `authenticate`, `refreshSession` et `signOut`, qui utilisent `sessionRefreshMutex`. Une course restait donc possible entre la lecture du compte cible et le commit du marqueur local.

La branche cible expose maintenant `SupabaseAuthRepository.withSessionLock`, qui détient le mutex d'authentification pendant l'action suspendue et le libère dans `finally`. Le parcours Compose enveloppe l'adoption transactionnelle avec ce verrou. L'ordre retenu est session → stockage ; le code sous verrou n'effectue pas de réseau. La session est relue pendant que sign-in/refresh/sign-out sont bloqués, puis le service conserve le verrou de stockage pour vérifier le digest ZIP, l'empreinte du profil et committer le registre.

**Statut :** correction source présente, non compilée et non testée. Ajouter à la campagne finale : concurrence sign-out/refresh/adoption, changement de compte pendant SAF, annulation, erreur de commit et contrôle d'absence de deadlock avec import/export. Ce lot ne valide pas encore l'UX sur appareil.


## Lot AB — alias de ressources OCR multilingues

Le parseur local reconnaissait les libellés français/anglais, mais manquait plusieurs libellés courants des langues déjà traitées par le routage OCR. Ajout d'alias espagnols, italiens et russes pour nourriture, bois, acier, carburant, diamants et or : `comida/cibo/еда`, `madera/legno/дерево`, `acero/acciaio/сталь`, `gasolina/benzina/бензин`, `diamantes/diamanti/алмазы`, `oro/золото`.

Nouveau test `MultilingualResourceOcrRegressionTest` : six ressources russes, six premières ressources espagnoles/italiennes sans double comptage de catégories, et séparation puissance explicitement libellée / ressources russes. Ce lot améliore les alias textuels uniquement ; il ne prétend pas résoudre les écarts historiques de géométrie OCR, bâtiments ou robots. Tests non exécutés.


## Lot AC — libellés allemands de ressources

Extension des alias OCR aux libellés allemands : `Nahrung`, `Holz`, `Stahl`, `Benzin`, `Diamanten` et `Gold`. Le test multilingue couvre désormais également ces six libellés et vérifie que les quantités restent affectées à leurs catégories respectives. Il s'agit toujours d'une reconnaissance textuelle, pas d'une validation de captures réelles. Tests non exécutés.


## Lot AD — OCR turc et correction du fixture allemand

Ajout des alias turcs de ressources au parseur local : `Yiyecek` (nourriture), `Odun` (bois), `Çelik` (acier), `Benzin` (carburant), `Elmas` (diamants) et `Altın` (or). Un test vérifie les six catégories, les quantités et l'absence de puissance inventée.

La revue du lot a aussi repéré que le test allemand utilisait des séquences littérales `\\n` au lieu de véritables retours à la ligne ; le fixture est corrigé pour exercer six lignes OCR distinctes. Tests non exécutés ; aucune compilation, APK ou Action lancée.


## Lot AE — inventaire réel des langues de l'application (12/12/2026)

La vérification du modèle `AppLanguage` et du sélecteur Compose corrige le comptage : **l'application propose actuellement six langues sélectionnables**, et non neuf : français (FR), turc (TR), russe (RU), chinois simplifié (ZH), allemand (DE) et anglais (EN).

Il faut distinguer le sélecteur de langue de l'OCR :
- Espagnol et italien : quelques alias de ressources sont reconnus par le parseur, mais ces langues ne sont pas proposées dans `AppLanguage`.
- Japonais et coréen : moteurs ML Kit spécialisés sélectionnables par code dans le routage OCR, mais pas de choix correspondant dans le sélecteur de l'application.
- Turc : déjà une langue d'interface sélectionnable ; le lot AD complète les alias OCR de ressources.
- Russe, allemand, chinois, français et anglais : présents dans le modèle de langue, avec des couvertures OCR différentes ; cela ne prouve pas une traduction complète de tous les écrans.

**Décision :** ne pas annoncer neuf langues entièrement prises en charge. La couverture complète doit être mesurée séparément pour l'interface, les libellés OCR, les dictionnaires du jeu et les tests sur captures réelles. Aucun changement de sélecteur n'est fait dans ce lot.


## Lot AG — nouveau tableau de bord Android (12/12/2026)

La cible `android/rebuild-from-main` conserve désormais un véritable écran d'accueil organisé en centre de commande, au lieu de placer les réglages de capture en première section.

### Présentation livrée dans le code
- En-tête du profil actif avec son nom et le sélecteur de langue.
- Vue d'ensemble avec quatre cartes Héros, Robots, Ressources et Captures ; chaque carte ouvre directement l'écran correspondant.
- Neuf accès rapides : Héros, Robots, Ressources, Événements, Codes cadeaux, Idées, Alliance, Paramètres et Historique.
- Cartes de raccourci localisées en FR/EN/DE/TR/RU/ZH.
- Dernière capture et son aperçu conservés ; la carte capture/détection et les autorisations sont déplacées après la vue d'ensemble et les accès rapides, sans retirer les commandes existantes.
- Puissance, niveau Prison/QG, incertitude et rôle joueur conservés.
- Contenu centré avec largeur maximale 1000 dp ; grille des raccourcis à deux colonnes sur téléphone/largeur compacte et trois colonnes à partir de 720 dp.
- Navigation des raccourcis reliée aux onglets existants dans `LandsOfJailApp.kt`.

### Fonctions vérifiées déjà présentes — pas de duplication
- Onglets Paramètres, Idées et Codes déjà déclarés et raccordés.
- Codes identifiés comme codes cadeaux Land of Jail.
- Sous-onglets Ressources Préparation SvS, Objectifs et Journal événements présents.
- Les cartes Héros et Robots, l'édition manuelle des héros, le CRUD robots, la déconnexion confirmée dans `SupabaseAccountCard` et les fonctions d'export/import restent inchangés par ce lot.
- L'espace Alliance est seulement accessible par le raccourci ; son chantier de restauration/validation est le point 1 séparé et n'est pas traité ici.

### Couverture / limites
- Nouveau `DashboardLayoutTest.kt` : deux tests du seuil de largeur (2 colonnes jusqu'à 719 dp ; 3 colonnes dès 720 dp).
- Vérification statique des callbacks : les neuf raccourcis et les quatre cartes de synthèse pointent vers les onglets attendus.
- Tests non exécutés ; pas de compilation, APK ou workflow Actions. Rendu réel, navigation tactile, portrait/paysage, tablette et restauration d'état restent à valider pendant la campagne finale.
- Aucun changement sur `main`, les branches historiques, Web ou Supabase.

**Statut du point 2 — tableau de bord : présentation et navigation implémentées, test de breakpoint écrit, validation d'exécution/appareil différée à la campagne finale. Le point 1 Alliance/roster n'a pas été commencé.**


## Lots AH–AJ — restauration de l’espace Alliance et du roster (12/12/2026)

### AH — permissions Android alignées sur les droits serveur
- Les capacités de l’interface sont maintenant calculées depuis le rang cloud confirmé par Supabase, jamais depuis le rang local modifiable.
- R4/R5 : publier une annonce, créer une invitation, traiter les demandes et consulter les vérifications.
- R5 (et développeur autorisé au rang R4) : modifier les rangs, transférer le rôle R5, épingler/désépingler et supprimer une annonce.
- Le transfert R5 est proposé seulement vers un membre déjà R4.
- Les R1–R3 ne déclenchent plus la lecture des messages réservés aux officiers ; leur boîte de notifications personnelles reste accessible.
- Ajout des commandes d’épinglage et de suppression avec confirmation. Supprimer une annonce ne prétend pas effacer les notifications déjà distribuées.

### AI — récupération d’adhésion, demandes et synchronisation du roster
- Ajout d’une récupération des adhésions cloud du compte connecté, avec possibilité de relier une adhésion existante sans devoir retrouver un ancien code d’invitation. L’état cloud de l’écran est réinitialisé lorsque le compte authentifié change, pour éviter de conserver le roster de l’utilisateur précédent.
- Ajout de la lecture des propres demandes d’adhésion (pending/approved/rejected), de l’envoi d’une demande par serveur/tag/pseudo/rang souhaité et du lien de l’alliance après approbation.
- L’interface masque création, invitation et nouvelle demande lorsqu’une adhésion cloud existante est détectée, afin d’éviter les doubles adhésions accidentelles depuis l’application.
- Après approbation par R4/R5, le roster et les vérifications sont rechargés immédiatement.
- Ajout d’une action explicite pour synchroniser le profil joueur actif vers `player_profiles`, source du roster cloud. La sauvegarde complète `game_account_profiles` reste distincte.
- Correction importante : la synchronisation du roster n’écrase plus `troop_data` avec un statut artificiel `not_provided`.
- Les identifiants de membres ajoutés localement utilisent désormais UUID ; serveur, pseudo, alliance et puissance sont bornés/validés dans le formulaire.
- Le rang local est clairement indiqué comme informatif et sans effet sur les droits cloud.

### AJ — tests et contrôles statiques ajoutés
- `AllianceUiPermissionsTest.kt` : 5 cas R1/R2/R3/R4/R5 et développeur R4.
- `AllianceAnnouncementSecurityTest.kt` : 4 contrôles statiques des politiques SQL, de la boîte privée, du broadcast et du filtrage push.
- `AllianceProfileSyncWiringTest.kt` : 3 contrôles du raccordement roster, du compte authentifié et de la séparation avec la sauvegarde complète.
- `AllianceMembershipRecoveryTest.kt` : 3 contrôles de récupération d’adhésion et de suivi de demande.
- Avec les 2 tests de disposition du tableau de bord du lot AG : 17 nouveaux cas écrits dans cette séquence. Aucun n’a été exécuté.

### Vérifications Supabase en lecture seule — aucun changement distant
- Le projet distant indique 34 migrations appliquées ; la branche cible contient 25 fichiers de migration. Les six migrations de base qui créent et sécurisent la plateforme Alliance ne sont pas présentes dans le dépôt. La reconstitution complète d’un projet vide n’est donc pas reproductible à partir de cette seule branche.
- Les RPC d’invitation `create_alliance_invite` et `accept_alliance_invite` existent bien dans le projet distant : l’absence de leur migration source dans le dépôt est un défaut de traçabilité/reproductibilité, pas une absence runtime.
- La contrainte unique actuelle de `alliance_members` porte sur le couple alliance/utilisateur, pas sur l’utilisateur seul. `accept_alliance_invite` et `submit_alliance_join_request` ne garantissent pas côté serveur qu’un compte n’appartient qu’à une alliance. Le garde-fou Android évite le parcours normal vers une deuxième adhésion, mais ne remplace pas une contrainte/RPC serveur.
- Aucun RPC de sortie volontaire (`leave`) ou d’exclusion d’un membre (`remove/kick`) n’a été trouvé. Le changement d’alliance et le retrait propre d’un membre restent donc impossibles à gérer complètement depuis l’application.
- `private.app_developers` a RLS désactivé. Les contrôles de privilèges effectifs n’ont pas montré de droits directs SELECT/INSERT/UPDATE/DELETE pour `anon` ou `authenticated`, mais l’alerte RLS reste un point de défense en profondeur à traiter séparément.
- Les fonctions et tables ont été inspectées en lecture seule. Aucun SQL/DDL, aucune donnée Supabase et aucune migration distante n’ont été modifiés.

**Statut du point 1 :** parcours Android de roster, permissions R4/R5, annonces, notifications, demandes et récupération d’adhésion nettement complétés. Il reste des blocages serveur (unicité d’adhésion, sortie/exclusion, historique de migrations et RLS de défense en profondeur). Ils ne sont pas corrigés sans autorisation explicite de modifier le schéma Supabase. Tests/build/APK différés à la campagne finale.


## Réconciliation fraîche des deux dépôts GitHub — 12/12/2026

### Dépôts, références et branches
- GitHub 1 : `Macfly125/Land-of-jail-assistante-`.
- GitHub 2 : `macmaxpayne7700-sketch/-Loj-3`.
- Les deux branches `main` sont exactement au même commit `592b02bbe25cf575beaa6bb1983b6cbb95f3465a`.
- La branche de travail demeure `android/rebuild-from-main` dans GitHub 2.
- Les quatre branches historiques `audit/amelioraciones-android` et `audit/ameliorations-android` (une de chaque nom dans chacun des deux dépôts) restent des archives divergentes. Aucun merge direct n'est sûr.

### Comparaison des branches portant « amelioraciones » (nom espagnol)
- GitHub 1 : 71 fichiers ; GitHub 2 : 74 fichiers.
- 71 chemins communs, 66 blobs identiques, 5 chemins modifiés.
- GitHub 2 ajoute exactement trois chemins : `AccountBackupArchive.kt`, `AccountBackupArchiveTest.kt` et `docs/ANDROID_RESTORE_AUDIT_2026-12-09.md`.
- La branche cible possède déjà une architecture d'archive ZIP plus récente (`PlayerProfileBackupArchive`) et des tests de sauvegarde/restauration adaptés au modèle multi-profils. L'ancienne archive mono-compte n'est donc pas copiée telle quelle.

### Comparaison des branches portant « ameliorations » (nom français)
- GitHub 1 : 169 fichiers ; GitHub 2 : 191 fichiers.
- Les 169 chemins GitHub 1 existent dans GitHub 2 ; 143 blobs sont identiques et 26 chemins ont évolué.
- GitHub 2 ajoute 22 chemins, dont huit éléments de code/tests autour du résolveur de données des calculateurs, de l'historique idempotent, de l'ownership local, de la migration/namespace/transition de l'espace de travail et du service FCM, plus documentation, fonction push et migration.
- La migration `20261208110000_alliance_push_tokens.sql` et `supabase/functions/send-alliance-push/index.ts` sont présentes dans la branche cible. Le service FCM existe également, avec une implémentation cible différente.
- Les 23 migrations historiques de GitHub 1 et les 24 de GitHub 2 sont toutes retrouvées par nom dans la branche cible, qui en suit 25. Elle contient en plus la migration de profils privés `20261123124619_add_private_game_account_profiles.sql`.

### Tests historiques : inventaire par chemins, pas par exécution
- GitHub 1, branche française : 38 fichiers de test (33 unitaires + 5 instrumentés).
- GitHub 2, branche française : 46 fichiers (41 unitaires + 5 instrumentés).
- Avant les ports de cette réconciliation, la cible avait 44 fichiers unitaires et aucun répertoire `src/androidTest`.
- Les deux branches historiques ont 14 chemins de tests unitaires communs à la cible ; 10 blobs GitHub 2/cible étaient identiques et 4 ont été enrichis ou adaptés dans la cible.
- Les fichiers historiques sans chemin identique dans la cible ne sont pas tous des fonctions manquantes : plusieurs ont été remplacés par des tests renommés et une architecture différente. Les écarts fonctionnels ci-dessous sont les seuls à conserver comme tâches explicites.

### Ports et décisions effectués dans cette reprise
- `OcrImagePreprocessor.kt` et `RussianTesseractOcr.kt` ont le même blob SHA dans l'ancien audit GitHub 2 et dans la branche cible.
- Port direct du scénario de prétraitement du badge de puissance dans `OcrImagePreprocessorRegressionTest.kt` avec Robolectric, sans ajouter de dépendance de test unitaire.
- Restauration du runner Android instrumenté et des dépendances Compose/AndroidX Test.
- Port adapté de `RussianTessdataAssetInstrumentedTest.kt` : vérification du modèle russe embarqué (taille épinglée 3 861 738 octets), OCR cyrillique hors ligne et passage de six ressources russes dans le parseur cible. L'ancien scénario de dix catégories n'est pas repris car le parseur cible ne prend en charge que ses six catégories de ressources.
- `fix/gemini-quota-handling` a le même HEAD `13d561e8cdf7d314eb429d3698612a40511aa9b6` dans les deux dépôts. Le helper de détection du quota Gemini et les réponses HTTP 429 sont déjà présents dans le `server.ts` de la branche cible : aucun port supplémentaire requis.

### Écarts historiques encore ouverts après adaptation
1. **Workspace / changement de compte :** les trois modèles historiques `WorkspaceMigrationPolicy`, `WorkspaceStorageNamespace` et `WorkspaceTransitionState` (et leurs tests) n'ont pas d'équivalent complet dans la cible. Le reset de l'écran Alliance lors d'un changement de compte est une protection d'interface partielle, pas une machine d'état complète garantissant l'isolation de tous les espaces, synchronisations et leases.
2. **Résolution des données des calculateurs :** `CalculatorDataResolver` et ses modes MANUAL/AUTOMATIC/MIXED ne sont pas présents dans la cible. La provenance et l'incertitude de certaines observations existent, mais le résolveur historique complet, les conflits d'horodatage et la libération d'un override manuel ne sont pas démontrés.
3. **Historique idempotent :** le helper historique `prependOrReplaceById` et ses garanties de déduplication/remplacement/limite ne sont pas présents sous cette forme dans la cible. Vérifier les historiques d'analyses et d'événements avant de décider du port.
4. **Robots :** les tests historiques d'identité, de fusion et de snapshots ont des équivalents partiels dans `RobotRecordMergeTest` et le rapprochement de portraits. L'identité stable, la provenance par champ et les limites de détection OCR robot ne sont pas encore couvertes de bout en bout.
5. **Bâtiments/OCR :** `RussianBuildingAbbreviationOcrTest` n'a pas d'équivalent complet ; le niveau QG russe est traité, mais pas un modèle générique de niveaux de bâtiments. `RobotOcrBoundaryTest` et la suite historique complète du parseur ne sont pas portées à l'identique.
6. **UsageStats :** les tests historiques du détecteur Android ne sont pas remplacés par les seuls tests du reducer d'événements. Les scénarios réels de permissions, révocation, service et cycle de vie restent dans la campagne appareil.
7. **Localisation des services/UI :** `ServiceLocalizationTest`, `ItalianCaptureLocalizationTest`, `LegacyUiTranslationDictionaryTest`, `LocalizedPowerFormattingTest`, `ProgressionCoachLocalizationTest` et `SecondaryDynamicLocalizationTest` ne sont pas tous remplacés par des tests équivalents. Le sélecteur cible propose six langues ; ne pas recopier des assertions historiques qui supposent sept langues.
8. **Tests instrumentés obsolètes :** `CaptureRestoreInstrumentedTest` appelle l'ancienne API de capture persistée et n'est pas compatible avec la nouvelle file d'analyse durable ; ses scénarios sont remplacés par les tests actuels de file, nettoyage et archive. `MainActivitySmokeTest` vérifie l'ancienne marque textuelle. `ResourceNestedListsTest` dépend d'anciens tags Compose et d'un écran SVS absent sous cette forme : adaptation nécessaire avant tout port.

### Conclusion de la réconciliation
- Aucun merge de branche historique, aucune modification de `main`, aucun changement distant Supabase.
- Les ports réalisés sont ciblés et adaptés à l'architecture actuelle.
- Les points 1 à 8 restent inscrits comme écarts ou validations finales ; ne pas considérer la réconciliation globale terminée tant que ces points ne sont pas traités ou explicitement classés « non retenus ».


### Comptage après les ports du 12/12
- Cible actuelle après les lots AF–AG : 47 fichiers de tests unitaires/Robolectric sous `src/test`, plus 1 fichier instrumenté sous `src/androidTest` contenant 3 scénarios.
- Le test de prétraitement OCR repris de l'historique est exécuté par Robolectric ; les trois scénarios russes nécessitent un émulateur/appareil et n'ont pas été lancés.
- Les répertoires AndroidTest sont maintenant configurés dans Gradle ; cela ne signifie pas que les tests ont compilé ou réussi.


### Lots AF–AG — résolveur calculateur et historique idempotent

- Le résolveur CalculatorDataResolver était déjà intégré dans CalculatorDataPolicy.kt de la branche cible : modes MANUAL/AUTOMATIC/MIXED, priorité aux corrections manuelles en MIXED, exclusion des OCR incertains, conflit sur valeurs différentes au même horodatage et libération explicite de l'override.
- Port des 10 scénarios historiques du résolveur vers CalculatorDataResolverTest.kt pour verrouiller le comportement réel de la cible. Aucun doublon de classe de production n'a été ajouté.
- Port de prependOrReplaceById dans IdempotentHistory.kt, avec identifiant non vide, remplacement par ID stable, déduplication et limite optionnelle.
- mergeNewAnalysis utilise maintenant cet helper avec l'ID stable de ScreenshotAnalysis, afin qu'une reprise/relecture de la même capture remplace son entrée au lieu de créer une seconde ligne d'historique.
- Ajout des six tests historiques d'idempotence : remplacement, insertion en tête, déduplication, limite, ID vide et limite non positive.
- Les tests sont écrits mais non exécutés. Aucun build, APK ou workflow Actions lancé.

### Workspace — décision de portage après comparaison

- Le trio historique WorkspaceMigrationPolicy / WorkspaceStorageNamespace / WorkspaceTransitionState n'est pas présent tel quel dans la cible.
- La cible possède déjà un registre d'appartenance par profil (PlayerProfileOwnership) et une transaction d'adoption/restore, mais l'écran Alliance ne constitue pas à lui seul une isolation de toutes les préférences joueur par compte.
- Ne pas copier la politique historique de migration : ses clés et son propriétaire LocalProfileOwnership ne correspondent pas au registre actuel PlayerProfileOwnership, et une migration des préférences globales vers des espaces nommés exigerait un inventaire exhaustif et une preuve ZIP avant toute écriture.
- Écart conservé ouvert : concevoir une machine d'état de changement de workspace réellement branchée au chargement, à l'affichage, aux autosaves et aux leases cloud. La simple addition d'une classe pure non utilisée ne fermerait pas le risque.


### Lot AH — isolation lors du changement et de la création de profil

- Correction d'une course d'autosave : l'identifiant du profil à sauvegarder est maintenant capturé avant le passage sur IO et réutilisé pour le snapshot, la liste persistée et `active_profile_id`. Une sauvegarde ne peut plus mélanger le contenu du profil A avec l'identifiant du profil B relu plus tard.
- `switchGameProfile` invalide les générations d'autosave en attente avant de changer de profil ; un ancien travail différé ne peut donc pas écraser le profil nouvellement actif.
- La création d'un nouveau profil réinitialise désormais aussi les champs auparavant oubliés : journal d'événements, espace Alliance, lien cloud Alliance, cases SvS, objectifs, langue et rôle. Ces valeurs ne peuvent plus rester héritées du profil précédent dans l'état Compose.
- La création invalide également les autosaves en attente avant de basculer vers le nouveau profil.
- Le verrou `BackupStorageCoordinator` protège les écritures ; un autosave qui avait déjà acquis le verrou termine avant la transition, et les générations anciennes en attente deviennent obsolètes.
- Limite restante : ceci sécurise le changement entre profils locaux. Cela ne démontre pas encore l'isolation globale de chaque préférence par compte Supabase ni la migration complète des espaces de routines/développement.
- Tests unitaires et tests appareil à ajouter/exécuter en campagne finale ; aucune exécution, aucun build/APK/Actions dans ce lot.


### Lot AI — inventaire des préférences globales restantes

- La routine hors-jeu actuelle est stockée sous `loj_assistant` / `routine_items_v1`, donc au niveau application, pas dans `SavedPlayerProfile`. Elle est également incluse comme snapshot global dans l'archive ZIP. Le changement de profil local ne la change pas.
- Aucun composant ou stockage `development_tracker` / `WorkspaceStorageNamespace.ProfileStore.DEVELOPMENT_TRACKER` n'a été retrouvé dans l'arbre Kotlin de la branche cible ; ne pas créer un magasin vide ni migrer des clés historiques sans source de données actuelle.
- Le cache des codes cadeaux (`gift_codes_cache_v1`) et les préférences d'interface/permissions restent des données globales ou Android, non des données joueur à migrer automatiquement.
- Décision produit encore nécessaire avant migration : garder la routine comme planning partagé entre profils ou la rendre propre à chaque profil/compte. En attendant, conserver le stockage et le ZIP global existants pour ne pas déplacer ni perdre la routine.
- La machine d'état historique Workspace ne doit donc pas être branchée à un renommage global des préférences : il faut d'abord établir le périmètre exact des données joueur vs globales.

### Lot AJ — restauration cloud verrouillée sur la session authentifiée

- Audit du chemin `restoreCloudPlayerProfile` : la session et le registre d’ownership étaient relus dans `BackupStorageCoordinator.withExclusive`, mais le verrou commun aux opérations d’authentification n’était pas tenu pendant le commit.
- Une déconnexion ou un changement de compte pouvait donc se produire entre la vérification de `authenticatedUserId` et le commit local. La lecture « sous verrou de stockage » ne suffisait pas à stabiliser l’identité.
- Correction sur `android/rebuild-from-main` : la restauration prend maintenant `authRepository.withSessionLock` avant `BackupStorageCoordinator.withExclusive`, puis vérifie l’identité, attribue l’ownership et commit le profil + propriétaire dans le même éditeur.
- Ordre de verrouillage explicite : session → stockage, identique au flux d’adoption ZIP. Aucun appel réseau n’est effectué dans cette section critique.
- Le verrou est conservé jusqu’au retour du commit local ; un sign-out ou une nouvelle authentification attend donc la fin de la restauration. En cas de session différente du propriétaire cloud, la restauration reste refusée.
- Statut : correctif de code présent, non compilé/non testé. Ajouter à la campagne finale les scénarios restauration vs sign-out, restauration vs nouvelle connexion, mismatch de propriétaire, échec de commit et annulation coroutine. Aucun build, test ou workflow Actions lancé.

### Lot AK — décision fonctionnelle sur les trois composants Workspace historiques

Comparaison directe des sources de `audit/ameliorations-android` avec le modèle cible :

- `WorkspaceMigrationPolicy` migre une liste de clés SharedPreferences historiques (`alliance_workspace`, `analyses`, `heroes`, `resources`, `current_power`, `local_game_profiles_v1`, `active_game_profile_v1`) vers un namespace par propriétaire. Dans la cible, ces données joueur sont déjà des champs de `SavedPlayerProfile` dans `player_profiles_v1` ; recopier ces clés créerait un deuxième chemin de vérité et risquerait de réintroduire des valeurs globales obsolètes. Les enums/markers de l'ancienne politique ne sont pas ceux du `ProfileOwnershipRegistry` actuel.
- `WorkspaceStorageNamespace` crée des fichiers de préférences distincts par compte et par store `OFFLINE_ROUTINE`/`DEVELOPMENT_TRACKER`. La routine cible est explicitement partagée au niveau application (`routine_items_v1`) et transférée comme snapshot global dans le ZIP ; aucun `development_tracker` actif n'a été retrouvé. Le namespace historique ne doit donc pas être porté sans décision produit sur la routine.
- `WorkspaceTransitionState` masque le workspace pendant un changement d'identité et invalide les leases de synchronisation. La cible n'a pas de workspace racine unique par session : elle conserve plusieurs profils locaux simultanément et permet de choisir le profil actif indépendamment du compte connecté. Ajouter cette machine d'état seule ne protégerait ni les écrans ni les autosaves puisqu'elle ne serait pas branchée aux vrais points de lecture/écriture.

Garanties actuelles réellement repérées :
- `ProfileOwnershipRegistry` distingue profil invité, legacy non réclamé, compte et marqueur invalide ; la synchronisation est autorisée seulement pour le propriétaire exact.
- `CloudProfileBatchIdentity` épingle les envois multi-profils au compte de départ ; les appels suivants arrêtent le lot si le compte change. Trois tests existent (refresh même compte, changement de compte, session initiale absente), non exécutés.
- `switchGameProfile` invalide les autosaves en attente avant de changer de profil et recharge les champs de l'autre `SavedPlayerProfile` ; les analyses en cours bloquent le changement.
- Le lot AJ verrouille maintenant la restauration cloud avec `withSessionLock` avant le verrou de stockage, empêchant un sign-out ou une nouvelle connexion entre contrôle d'ownership et commit.

Décision : **ne pas porter** les trois fichiers historiques en l'état. Le modèle local multi-profils cible est la bonne source de vérité ; l'ownership et les opérations cloud doivent rester des contrôles autour de ces profils, pas créer un deuxième stockage par compte.

Limite explicitement non close : les profils locaux restent présents et consultables sur l'appareil après changement de session ; le registre empêche leur synchronisation par un autre compte, mais ne masque pas les profils locaux selon la session. Si l'exigence produit devient « un compte connecté ne doit pas voir les profils locaux appartenant à un autre compte », il faudra concevoir une vraie transition intégrée à l'écran racine, au chargement, aux autosaves et aux leases cloud, avec écran verrouillé pendant le chargement. Ce n'est pas démontré ni implémenté par la simple politique historique.

Statut : comparaison fonctionnelle des trois sources effectuée ; décision de non-port motivée. Les tests de concurrence restent à exécuter dans la campagne finale. Aucun test/build/Actions, aucune modification `main`, branche historique ou Supabase.

### Lot AL — tests historiques d'identité, fusion et snapshots robots

Comparaison directe de `RobotIdentityTest`, `RobotProfileMergeTest`, `RobotProfileSnapshotTest` avec `RobotRecordMergeTest` et `RobotPortraitMatcherTest` de la cible :

- Identité canonique : alias Hercules α/Alpha, Phantom Cat/Chat Fantôme, casse, espaces, accents et ponctuation sont déjà couverts par `canonicalRobotIdentity` et les tests cibles. Valiant/Scorpio et les noms inconnus distincts sont également testés. L'ancien helper `findRobotIdentityMatch` n'existe pas dans la cible ; le contrat cible est la fusion par identité canonique, pas une API de recherche avec exclusion d'ID. Les scénarios de déduplication sont donc remplacés, mais pas portés ligne pour ligne.
- Fusion fiable : la cible préserve les valeurs non incertaines, complète les champs absents, remplace une observation ancienne marquée incertaine par une nouvelle observation fiable, fusionne les compétences et ignore les noms vides. Les tests cibles couvrent ces règles principales.
- Limite de modèle confirmée : `RobotRecord` cible ne contient ni ID stable, ni `source`, ni `champsIncertains`, ni `portraitUri`. L'incertitude est portée au niveau du record (`incertain` + raison) et les valeurs non incertaines existantes sont traitées comme fiables. L'ancien contrat de provenance manuelle et d'incertitude indépendante par champ n'est donc pas équivalent.
- Portraits : les scénarios historiques de préservation/round-trip/isolement des URI de portrait ne sont pas applicables au modèle cible actuel, qui n'a pas de champ portrait dans `RobotRecord`. `RobotPortraitMatcherTest` ne prouve que le rapprochement avec le catalogue, pas le stockage d'images de robot.
- Snapshots : les anciennes classes `LocalGameProfileSnapshot`/`LocalGameAccountProfile` ne sont pas le modèle cible. Les robots résident dans `SavedPlayerProfile`; l'isolement doit être vérifié par les tests de profil et de sauvegarde ZIP, pas en important les anciennes classes.

Décision : conserver `canonicalRobotIdentity` et `mergeRobotRecords`; ne pas recopier les anciens tests/classes de snapshot ou de portrait. Ne pas ajouter un champ d'ID ou de provenance par champ sans décision fonctionnelle, car cela change le schéma sérialisé et les règles de fusion.

Manques à garder dans le registre final : décider si les robots doivent réellement supporter des portraits persistés et une provenance par champ ; si oui, définir migration JSON rétrocompatible et tests d'archive avant implémentation. En attendant, les garanties de l'ancien `RobotProfileMergeTest` relatives aux portraits et aux champs OCR incertains restent **non couvertes / non retenues**, pas « réussies ».

Statut : comparaison statique effectuée ; équivalences et différences documentées. Aucun code robot modifié, aucun test exécuté, aucun build/Actions.

### Lot AM — bâtiments/OCR et frontière des cartes robots

- Comparaison de `RussianBuildingAbbreviationOcrTest` et `RobotOcrBoundaryTest` de la branche historique avec le parseur et les tests cibles.
- Cible : le parseur actuel produit puissance, ressources, héros et catégorie d'écran. Son `LocalOcrExtraction` ne contient pas de collection `buildingLevels` ni de collection `robots`; le modèle cible `RobotRecord` est alimenté par un autre chemin. Il ne peut donc pas satisfaire les assertions historiques qui attendent `result.buildingLevels`, `result.robots`, niveaux d'entrepôt/caserne/infirmerie/centre robot, ou extraction de cartes robot par OCR.
- Déjà présent : reconnaissance russe du QG `Офис начальника` + `Ур.` et du niveau Forticlad dans le chemin power, couverte par `RussianHeadquartersOcrRegressionTest`; reconnaissance multilingue des six ressources, couverte par `MultilingualResourceOcrRegressionTest`; frontières de cartes robots couvertes partiellement dans l'ancien audit mais pas par ce parseur cible.
- Le test historique `RussianBuildingAbbreviationOcrTest` démontre une capacité plus large (warehouse, barracks, infirmary, command center, gate, robot yard, cell, comms, factory, kitchen) qui n'a pas d'équivalent dans le modèle cible. Ne pas copier le test tel quel : il ne compilerait pas et imposerait un contrat de données absent.
- Décision : garder le parseur cible actuel pour ses catégories réellement prises en charge ; ouvrir un chantier produit/code distinct pour introduire un modèle générique de progression des bâtiments par profil, définir les identifiants canoniques et les langues/alias, puis connecter l'extraction OCR au flux de validation utilisateur et à la sauvegarde ZIP. Sans ce modèle, aucune extraction de bâtiments autre que le niveau QG/Forticlad actuellement ciblé ne doit être annoncée comme disponible.
- Robot OCR : l'ancien test de frontière exige une extraction structurée par carte (rareté, niveau, puissance, bonus, compétences, détection de titres de bâtiments sur 2–3 lignes, langues multiples). La cible a des modèles/merges robots et matching portrait, mais `LocalOcrExtraction` ne retourne pas les robots. Il faut une décision d'architecture avant de porter ce test.
- Statut : écart fonctionnel confirmé, non corrigé dans ce lot. Tests/build/Actions non lancés.

### Lot AN — UsageStats et localisation dynamique : état concret

**UsageStats**
- L'ancien `UsageStatsDetectorTest` contient 13 scénarios : pause explicite, fenêtre vide, verrou écran, dernier package repris, application suivante, tri d'événements, refus après pause, non-interactif, permission révoquée, cache conditionné par permission/appareil et indépendance de locale turque.
- La cible n'a pas les helpers historiques `resolveForegroundPackage`, `hasExplicitForegroundExit` ni `resolveEffectiveForegroundPackage`. Elle utilise `UsageForegroundEventState`, avec quatre tests actuels (sortie arrière-plan, transition la plus récente, événements anciens ignorés, retour au premier plan).
- Le service vérifie l'accès UsageStats avant interrogation et le lot antérieur a ajouté un traitement explicite de `SecurityException` en cas de révocation pendant `queryEvents`. Ce comportement doit être validé par test d'intégration/service, pas déduit des quatre tests du reducer.
- Décision : ne pas copier les 13 tests tels quels. Ajouter des tests ciblés sur le contrat cible : ordre temporel, transitions pause/stop, écran verrouillé/non interactif, absence d'événement, permission absente/révoquée, exception `queryEvents`, arrêt du service et absence de cache périmé. Garder les essais appareil (Android 26/33/34/35) pour la campagne finale.

**Localisation dynamique**
- Les tests historiques `ServiceLocalizationTest` et `SecondaryDynamicLocalizationTest` couvrent sept langues FR/EN/DE/TR/RU/ZH/IT et la traduction de termes dynamiques (prérequis, QG, coûts, ressources manquantes, robots).
- La cible expose actuellement six choix dans le sélecteur : FR, TR, RU, ZH, DE, EN. L'italien n'est pas sélectionnable ; JA/KO ont des routes OCR spécialisées mais ne sont pas des langues UI sélectionnables. Les alias OCR ES/IT n'équivalent pas à une traduction d'interface.
- Les helpers historiques `resolveServiceText` et `localizedDynamicUiText` ne sont pas présents sous ces noms dans la cible ; les tests ne sont pas portables tels quels. Les textes des services, notifications, dialogues et chaînes générées doivent être inventoriés sur le vrai chemin cible.
- Décision : conserver les six langues réellement proposées, sauf exigence produit explicite d'ajouter l'italien. Avant d'annoncer « localisation complète », ajouter une matrice par langue pour écrans, services, notifications, erreurs et textes dynamiques, puis tests ciblés sur les fonctions réellement utilisées.

Statut : comparaison statique faite, écarts consignés. Aucun test exécuté, aucun build/Actions.

