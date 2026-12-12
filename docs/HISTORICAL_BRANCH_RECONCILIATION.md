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

L'inventaire automatisé de la branche GitHub 2 `audit/ameliorations-android` compte 46 fichiers de tests Kotlin ; la cible en compte 30. Treize noms de fichiers sont identiques, ce qui ne suffit pas à démontrer l'équivalence des assertions. Trente-trois chemins historiques ne sont pas présents sous le même chemin dans la cible ; plusieurs sont remplacés ou renommés.

Tests/invariants historiques à rapprocher en priorité :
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

## Conditions de clôture du point 2

- [x] Arbres des branches historiques et de la cible inventoriés.
- [x] Grandes familles Android historiques classées : porter, adapter, remplacer ou écarter.
- [x] Workflows historiques classés selon leur rôle et leur coût.
- [x] Nombre de tests historiques/cible comparé ; manques instrumentés explicités.
- [x] Migrations Supabase inventoriées et rapprochées par version en lecture seule.
- [ ] Comparer assertion par assertion les 13 paires de tests de même nom.
- [ ] Comparer les 33 tests historiques sans chemin identique aux tests équivalents de la cible, puis enregistrer une décision par test.
- [ ] Vérifier les fixtures réelles de migration progression/Forticlad et les invariants de workspace/ownership.
- [ ] Comparer le SQL exact des 15 migrations à version divergente et les objets distants, sans écriture.
- [ ] Vérifier les différences restantes des ressources/docs GitHub 1 vs GitHub 2, puis consigner les décisions de conservation/archivage.

## Interdictions conservées pour cette phase

Aucun test, build, APK, workflow Actions, déploiement ou migration Supabase n'est lancé dans le cadre de la réconciliation. La phase de validation complète et la génération APK restent réservées à la fin du chantier.


## Rapprochement détaillé — tests historiques sans chemin identique (lot A)

Comparaison du contenu des tests historiques avec les tests et modèles actuels, sans exécution :

| Test historique | Équivalent actuel constaté | Décision / écart |
|---|---|---|
| `IdempotentHistoryTest` | `CaptureAnalysisQueueStoreTest` vérifie les IDs de file dupliqués et la récupération du premier élément valide. | Couverture seulement partielle : la file de capture n'est pas l'historique métier. Les garanties remplacement/préfixe/limite/ID vide de `prependOrReplaceById` ne sont pas prouvées par ce test cible. À réécrire si cette fonction ou cet historique existe encore ; sinon documenter la suppression du contrat. |
| `LocalProfileOwnershipPolicyTest` | Aucun test de politique d'ownership équivalent dans la cible. | Manquant et bloquant avant synchronisation multi-comptes : invité, héritage non réclamé, marqueur invalide et synchronisation uniquement vers le même UUID doivent être réintroduits avant adoption automatique. |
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

Les 33 chemins historiques sans correspondance exacte sont maintenant tous classés dans les lots A, B et C ou dans l'inventaire instrumenté déjà décrit. « Classé » ne signifie pas « équivalent » : les écarts listés restent des travaux ouverts et aucun test n'a été exécuté.


## Comparaison des 13 paires de tests de même chemin — clôturée

Le rapprochement des arbres Git confirme 13 chemins communs entre les 46 tests historiques et les 30 tests actuels :

- **10 fichiers strictement identiques par blob SHA** : `SeasonalLauncherIconTest`, `OnDeviceIdeaTranslatorTest`, `ProgressionCoachTest`, `ResearchCatalogTest`, `ResearchPlannerTest`, `SvSScoreCalculatorTest`, `TroopTrainingCatalogTest`, `RobotPortraitMatcherTest`, `ScreenRecognitionEngineTest` et `AllianceVerificationTimestampTest`. Aucun changement d'assertion entre ces versions.
- **`GiftCodeRepositoryTest`** : les 23 tests historiques sont conservés avec les mêmes noms et assertions essentielles ; la cible ajoute 3 tests de lecture bornée (limite exacte, dépassement, limite non positive). Aucun test historique n'a été retiré dans cette paire.
- **`ProgressionPlayerProfileTest`** : 40 noms de tests conservés ; l'assertion de round-trip complète est adaptée au schéma cible qui ajoute `calculatorObservations`, avec contrôle explicite de la migration des observations Warden Office niveau 16 et bois 500. Adaptation cohérente avec le nouveau schéma, pas une perte de couverture.
- **`ProgressionCatalogTest`** : différences métier confirmées et détaillées plus haut : cible Gate limitée au niveau 7 alors que l'historique documente des durées/coûts connus aux niveaux 8–10 ; plusieurs plafonds de bâtiments cash-only sont également plus bas sur la cible. Le test historique n'est pas interchangeable ; les données doivent être arbitrées séparément, sans réintroduire de coûts estimés comme valeurs exactes.

Les 13 paires sont donc comparées ; 10 sont identiques, une conserve les assertions avec 3 ajouts, une est adaptée au nouveau schéma et une révèle des différences de catalogue métier à arbitrer.
