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
