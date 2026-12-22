# Vague d'audits parallèles Android — 22 décembre 2026

Branche auditée : `android/rebuild-from-main`
HEAD audité : `55c8f0536578a09d83adbfcc0a747a05622c3b4c`
Aucun changement sur `main`, GitHub 1 ou Render.

Cette note rassemble les premiers contrôles indépendants des groupes A, B, D, F et G. Il s'agit d'un audit de code statique : aucun test, build, workflow GitHub Actions, aperçu PNG ni APK n'a été exécuté ou produit.

## A — Synchronisation et sauvegardes cloud (A1, audit initial)

Fichiers examinés :
- `ProgressionProfileStore.kt`
- `CloudProfilePendingSnapshotStore.kt`
- `CloudProfileAutoSyncWorker.kt`
- `CloudGameAccountProfilePayload.kt`
- tests `CloudProfilePendingSnapshotStoreTest.kt` et `ProgressionProfileStoreIsolationTest.kt`

Constats positifs :
- Les mises à jour Coach rechargent le dernier état sous le verrou commun, contrôlent le propriétaire et refusent les horodatages antérieurs.
- `save()` refuse une version modifiée ayant le même horodatage que la version enregistrée.
- La file cloud est liée au profil et au compte, avec générations persistantes, registre d'acquittement et écriture atomique.
- Le worker vérifie/rafraîchit la session avant de lire les profils, puis revalide l'appartenance du profil sous verrou avant l'écriture distante.
- Les tests présents couvrent la concurrence de génération, les acquittements après redémarrage, la corruption des compteurs et l'isolation des profils.

Point à clarifier avant toute modification :
- La restauration cloud est volontairement additive : un profil local portant déjà le même identifiant est ignoré, même si le cloud contient une version plus récente. Cela protège les modifications locales mais ne fusionne pas automatiquement les données distantes. Il faut vérifier le parcours UX et les éventuels chemins explicites de récupération avant de décider si une fonction de comparaison/restauration est manquante.

Statut : audit initial favorable, parcours de fusion/restauration à approfondir. Aucun correctif justifié à ce stade.

## B — Archives ZIP et transfert d'appareil (B1, audit initial)

Fichiers examinés :
- `PlayerProfileBackupArchive.kt`
- `PlayerProfileBackupArchiveTest.kt`

Constats :
- Les images sont copiées en flux vers des fichiers temporaires, avec SHA-256 et buffers de 8 Kio.
- À l'import, les images ZIP sont écrites sur disque temporaire ; les seules entrées gardées en mémoire sont les métadonnées et le JSON des profils, qui ont des limites dédiées.
- Le ZIP source est lui-même borné et validé avec son répertoire central avant publication.
- La publication d'une archive préparée utilise un fichier frère, vérification de taille/hash et remplacement atomique.

Statut : aucun défaut mémoire évident sur le chemin d'images inspecté. Continuer l'audit des interruptions, rollback, espace disque et transfert réel téléphone-tablette. Tests non exécutés.

## D — Profils, robots et progression (D1, audit initial)

Fichiers examinés :
- `ProgressionProfileStore.kt`
- `CloudGameAccountProfileRestorePlanTest.kt`
- `ProgressionProfileStoreIsolationTest.kt`
- `ProgressionPlayerProfileTest.kt`

Constats :
- Les observations OCR incertaines ne deviennent pas des stocks confirmés.
- Les niveaux manuels confirmés résistent à une observation OCR ultérieure.
- Les captures anciennes ne remplacent pas une capture plus récente.
- La restauration conserve la progression Coach avec le profil correspondant et rejette les propriétaires, identifiants, révisions et horodatages invalides.

Point à approfondir : la politique d'ajout seul lors de la restauration et la provenance exacte des niveaux importés doivent être suivies jusqu'à l'écran de confirmation.

Statut : protections de modèle/store déjà présentes ; audit de bout en bout à poursuivre. Aucun correctif ajouté.

## F — Interface Android (F1, audit initial)

Fichiers examinés :
- `DashboardScreen.kt`
- `DashboardLayoutTest.kt`
- `DashboardPreviewRenderTest.kt`
- `DashboardCoachTitleTest.kt`

Constats :
- Le tableau de bord contient déjà l'identité du jeu, la bannière prison, le Coach lié à l'alliance du profil actif et les huit raccourcis colorés.
- Les colonnes de raccourcis et de statistiques s'adaptent aux largeurs téléphone/tablette.
- Des tests contrôlent les contrastes, les libellés accessibles, les tailles et l'affichage du Coach.
- Un test instrumenté sait capturer deux PNG Compose (en-tête et raccourcis) dans le stockage privé de test.

Limite : ces captures n'ont pas été générées dans cette vague. L'apparence réelle reste à valider sur émulateur/appareil avant approbation.

Statut : base visuelle et tests présents ; validation visuelle réelle en attente.

## G — Langues et aide (G1, audit initial)

Fichiers examinés :
- `docs/DASHBOARD_LOCALIZATION_AUDIT.md`
- `DashboardScreen.kt`
- `ProgressionCoachLocalizationTest.kt`

Constats :
- Le contrat UI du tableau de bord est bien FR, EN, DE, TR, RU, ZH et IT.
- Le sélecteur de langue expose exactement ces sept langues.
- Le paramètre italien de `dashboardText` est obligatoire, évitant le repli silencieux vers l'anglais.
- Des tests couvrent les nombres et plusieurs messages du Coach dans les sept langues.

Périmètre à préserver : le japonais et le coréen ne sont pas des langues générales de l'interface ; ils restent limités aux contenus dédiés prévus.

Statut : audit initial favorable pour le tableau de bord et les messages Coach examinés. La couverture de toutes les pages et notifications reste à mesurer.

## Suite de la vague

1. A : vérifier le parcours de restauration et les révisions cloud de bout en bout.
2. B : compléter les scénarios d'échec/rollback et de transfert entre appareils.
3. D : vérifier les niveaux confirmés après import et les changements de profil.
4. F : poursuivre l'inspection des écrans secondaires et la préparation du rendu réel.
5. G : dresser la matrice de couverture de toutes les chaînes UI et notifications pour les sept langues.

Aucun test n'est déclaré réussi : les tests cités existent dans le dépôt mais n'ont pas été exécutés. Aucun APK intermédiaire ou final n'a été construit.


## Addendum — audits complémentaires (22 décembre 2026)

### H — Authentification obligatoire
- Le parcours invité de deux minutes a été supprimé conformément à la décision produit la plus récente.
- L'accès au contenu applicatif est conditionné à un identifiant Supabase authentifié et à une session vérifiée ; au retour dans l'application, l'accès est suspendu pendant la revalidation.
- Les textes du sas d'authentification existent dans les sept langues UI.
- Les anciens fichiers du mode invité ont été retirés.
- Limite restante : le choix explicite de la langue avant l'inscription/connexion n'est pas encore implémenté ; le sas suit actuellement la langue système.
- Tests ajoutés, mais non exécutés.

### G — Traductions italiennes des paramètres
- Le traducteur local de `SettingsScreen.kt` exige maintenant un argument italien explicite : aucun appel ne peut retomber silencieusement sur l'anglais.
- La chaîne d'aide sur la détection en arrière-plan a reçu sa traduction italienne.
- Le scan statique des appels de ce traducteur avait révélé cette seule omission.
- Tests/build non exécutés.

### B — Vérification approfondie des échecs ZIP et des restaurations
Fichiers réinspectés : `PlayerProfileBackupArchive.kt` et `PlayerProfileBackupArchiveTest.kt`.

Contrôles statiques confirmés :
- Le flux physique de l'archive est limité, y compris les octets de bourrage après les entrées ZIP ; `skip`, `mark` et `reset` ne permettent pas de contourner le compteur.
- Les entrées d'image sont écrites en flux vers des fichiers temporaires et nettoyées si la lecture ZIP échoue.
- Les fichiers restaurés sont copiés, synchronisés et vérifiés avant leur renommage vers leur nom final fondé sur SHA-256.
- Les fichiers préexistants sont réutilisés uniquement après vérification ; une image locale corrompue n'est pas remplacée.
- Si l'écriture des préférences échoue, l'ancien état est rétabli. Si le rollback échoue également, les fichiers restaurés sont conservés par sécurité, car l'état durable peut être incertain.
- Les tests présents couvrent notamment les limites physiques, les flux interrompus, le nettoyage des temporaires, les images existantes corrompues, le rollback confirmé et le rollback lui-même en échec.

Décision : aucun changement de code supplémentaire n'est justifié par cet audit statique. Les tests correspondants restent à exécuter sur Android ; les scénarios d'espace disque réellement insuffisant et le transfert physique téléphone-tablette restent à valider sur appareil.

### État d'exécution
Cette vague demeure un audit statique et des ajouts de tests/documentation. Aucun test Gradle, build Android, workflow GitHub Actions, rendu PNG, APK ou transfert réel n'a été exécuté dans le cadre de cet addendum.


### D — Progression Coach : import ZIP et isolation multi-profils
Fichiers réinspectés :
- `ProgressionProfileStore.kt`
- `ProgressionProfileMigration.kt`
- `ProgressionPlayerProfile.kt`
- `PlayerProfileBackupArchive.kt`
- tests `ProgressionProfileStoreIsolationTest.kt`, `ProgressionProfileIsolationTest.kt` et `PlayerProfileBackupArchiveTest.kt`

Constats de bout en bout :
- Le store écrit chaque progression sous une clé dérivée de l'identifiant du profil et vérifie que le profil retourné par la transformation conserve le même propriétaire.
- Les sauvegardes obsolètes ou modifiées avec un horodatage égal sont refusées ; les écritures sont sérialisées avec le coordinateur utilisé par l'import/export ZIP.
- La migration lit les anciennes sources du profil ciblé, vérifie l'identifiant embarqué et conserve les sources historiques au lieu de les supprimer prématurément.
- L'export migre/fige la progression de chaque profil avant de construire l'archive.
- L'import valide les clés Coach et leurs identifiants, remplace l'ensemble des clés de progression locales par l'instantané source, et retire les profils Coach propres à la tablette qui ne figurent pas dans l'archive.
- Un ZIP sans instantané de progression efface explicitement les anciennes données locales concernées et marque la migration comme terminée, afin d'éviter de ressusciter des valeurs d'un autre appareil.
- Les tests existants couvrent déjà la migration historique, l'import d'un Coach vide, le transfert de plusieurs profils, le nettoyage des clés locales et le rollback des préférences.

Renforcement ajouté :
- Nouveau test `zipRoundTripPreservesDistinctConfirmedCoachProgressForEveryPlayerProfile` : deux profils possèdent des niveaux manuels, stocks, objectifs principaux et horodatages différents ; après export, simulation d'une tablette avec progression parasite, puis import, le test vérifie la restitution séparée des deux progressions, le bon profil actif et l'élimination du profil parasite.

Décision : aucune anomalie de mélange ou d'écrasement n'a été démontrée par l'inspection statique. Le nouveau test complète la couverture, mais il n'a pas été exécuté. Les tests Android et un vrai transfert entre deux appareils restent obligatoires avant validation finale.


### E — File OCR : échec d'enregistrement de l'état terminal

Un cas de reprise a été corrigé après audit de la boucle de traitement :
- Si l'analyse et la validation utilisateur réussissaient, mais que l'écriture finale de la file échouait, l'état Compose restait auparavant à `analyzing`.
- Comme le traitement était déjà sorti de l'écran de validation, la ligne ne proposait plus le bouton de reprise des erreurs dans la session courante. Un redémarrage la normalisait bien en `waiting`, mais il ne devait pas être nécessaire pour retrouver une action de reprise.
- La ligne concernée est maintenant marquée `error` dans l'état en mémoire si l'écriture de l'état terminal échoue. La capture et son URI sont conservées ; le bouton existant « Réessayer les échecs » peut retenter l'écriture puis le traitement.
- Le même repli est appliqué si l'écriture de l'état d'erreur échoue après une erreur OCR. L'état durable non modifié reste récupérable au prochain démarrage.

Test ajouté : `failedTerminalQueueWriteLeavesOnlyTheReviewedItemRetryable`, qui vérifie le statut de reprise, la conservation de l'identifiant/URI/source et l'absence de modification des autres lignes.

Limite : ce test est ajouté mais non exécuté. Aucun build, test Gradle, workflow, rendu PNG ou APK n'a été lancé.


### F — File OCR : reprise au démarrage, inbox et nettoyage des captures

Audit statique complémentaire des chemins de reprise et de suppression :
- Un élément durable resté en `analyzing` après arrêt du processus est rechargé en `waiting`, avec progression remise à zéro ; l'identifiant, le fichier privé et la source sont conservés.
- Les files malformées, partiellement invalides, surdimensionnées ou contenant des identifiants dupliqués sont mises en quarantaine avant toute réécriture destructive. Une file mise en quarantaine bloque le nettoyage automatique des fichiers concernés.
- Une capture de l'inbox n'est retirée qu'après vérification de sa présence dans la file durable. Si l'effacement du marqueur échoue, l'inbox reste disponible ; le staging suivant déduplique la source déjà présente.
- Les URI partagées ne sont consommées qu'après relecture de la file persistée et vérification que toutes les sources sont présentes.
- Le nettoyage d'orphelins vérifie les références de toutes les files et de tous les profils avant suppression. Les fichiers récents, non UUID ou référencés sont conservés.
- « Fermer la file » retire les références durables seulement après réussite de l'écriture ; les fichiers libérés deviennent candidats au nettoyage différé de 48 h, et non à une suppression immédiate concurrente.

Décision : aucun défaut supplémentaire démontré dans ces chemins lors de l'audit statique ; les tests existants couvrent déjà la reprise après interruption, les corruptions/quarantaines, les références multi-profils et la conservation des captures en file. Les tests ne sont toujours pas exécutés. Une validation réelle du stockage et des arrêts forcés sur appareil reste nécessaire.


## Addendum G — rétention des images OCR dans les exports ZIP (2026-12-22)

- L’export ZIP parcourait les références d’images présentes dans les profils sans appliquer directement la fenêtre de rétention de 48 heures. Si le nettoyage périodique n’avait pas encore tourné, une capture expirée pouvait donc être ajoutée à une nouvelle archive.
- Ajout de `shouldIncludeBackupAnalysisImage`, avec la même frontière inclusive (48 h) que le nettoyage : une capture exactement à la limite reste admissible ; une capture plus ancienne est exclue.
- Les métadonnées et le texte OCR restent dans le profil exporté ; seul `imageUriString` est vidé pour une capture expirée.
- Une date absente ou illisible reste conservée par prudence, conformément au comportement fail-closed du nettoyage existant (ne pas détruire une référence dont l’âge ne peut pas être établi).
- Test unitaire ajouté pour la limite exacte, juste avant/après, et les dates inconnues.
- Limite : audit statique et ajout de test uniquement ; tests Android, build, lint, workflow et APK non exécutés.

- Complément restauration : les anciennes archives sont désormais validées sur leurs références d’origine, puis filtrées avec la même règle de 48 h avant publication des images. Une restauration ne peut donc pas faire réapparaître une capture expirée ; ses informations OCR restent présentes.
- Test complémentaire : le filtrage enlève uniquement le pointeur image expiré et conserve le texte OCR ainsi que les images récentes.


## Addendum H — sérialisation des migrations au démarrage (2026-12-22)

- L’audit a identifié une fenêtre de concurrence dans le chargement initial : la liste de profils était lue et la migration historique commençait avant l’acquisition du verrou partagé ; chaque sous-migration protégeait ensuite seulement son propre commit.
- Un autosave ou un nettoyage de rétention pouvait donc s’intercaler entre la lecture initiale et le premier commit de migration. La migration risquait alors de réécrire une liste calculée à partir d’un instantané antérieur.
- Le chargement initial, la lecture de la liste, la migration historique, la migration SvS/objectifs, le lien d’alliance cloud et l’historique Gorille sont désormais regroupés sous un même verrou réentrant `BackupStorageCoordinator.withExclusive`.
- Les verrous internes existants restent valides car le coordinateur utilise un `ReentrantLock`.
- Test statique ajouté pour vérifier que la lecture initiale et les étapes de migration se trouvent après l’acquisition du verrou extérieur.
- Tests Android/build/lint non exécutés ; pas d’APK.


## Addendum I — rechargement post-restauration ZIP atomique vis-à-vis du stockage

- Le rechargement après import ZIP relisait le snapshot des profils avant l'acquisition de ses verrous internes de migration.
- Une sauvegarde automatique ou une opération de rétention OCR pouvait donc s'intercaler entre la lecture initiale et les migrations post-restauration.
- Le corps complet de `reloadProfilesAfterBackupRestore` est désormais exécuté sous un seul `BackupStorageCoordinator.withExclusive`, de la première lecture jusqu'à la publication de l'état Compose.
- Les verrous internes restent compatibles avec le verrou extérieur réentrant.
- Test statique ajouté pour contrôler l'acquisition à l'entrée, la lecture initiale, la migration du lien cloud et la publication finale.
- Tests Android/build/lint non exécutés ; aucun APK produit.


## Addendum I — cloud profile restore publishes only the committed retention-safe snapshot

Audit of `restoreCloudPlayerProfile` found that the durable commit correctly merged image-retention tombstones from the latest stored profile snapshot, but the Compose state was then updated from the older pre-lock `nextProfiles` value. A later autosave could therefore reintroduce a stale image URI in memory even though the committed profile had already cleared it.

The restore transaction now returns `safeNextProfiles` only after the combined profile/ownership preference commit succeeds. The success path selects the active profile and updates all profile-backed Compose state from that exact committed list. A failed commit still follows the existing error path and cannot publish the candidate snapshot.

A static regression test, `cloudRestorePublishesTheExactRetentionSafeSnapshotThatWasCommitted`, checks merge/commit/return/publication ordering and rejects publication of the stale pre-lock list.

Validation is static only. Android unit tests, compilation, lint, emulator checks and APK generation were not run as part of this lot.


## Addendum J — batch cloud restore preserves durable image-retention tombstones

The grouped cloud-profile recovery path also built its destination list from an active-profile snapshot captured before acquiring the storage lock. Unlike the single-profile path, it did not merge image-retention tombstones from the latest durable profile list before committing. Its success handler then reread SharedPreferences outside the storage lock.

The batch restore now reads the latest durable profile list while holding the storage lock, merges it through `preserveRetainedAnalysisImagePointers`, commits that safe list, and returns the same committed list through the restore result. Compose state is updated from that returned value; it no longer performs an unguarded post-transaction reread.

A static regression test, `batchCloudRestoreMergesRetentionTombstonesAndPublishesItsCommittedSnapshot`, checks merge/commit/result/publication ordering.

Validation is static only. Android unit tests, compilation, lint, emulator checks and APK generation were not run as part of this lot.


## Addendum K — chantier visuel : inventaire du sac et finition Android

Demande utilisateur ajoutée au backlog de finition visuelle :

### Inventaire des ressources — onglet « Sac »
- Présenter pour chaque ressource deux quantités distinctes : la quantité générale visible sur la page principale du jeu et la quantité conservée « Dans votre sac ».
- Ne jamais additionner ni fusionner ces deux valeurs. Elles doivent être identifiables séparément dans l'interface et dans les données.
- Reprendre le principe pour toutes les ressources concernées, notamment essence/carburant, bois et acier, avec une présentation compacte en cartes ou lignes lisibles.
- Exemple fourni par la capture utilisateur : essence/carburant 31,8 M en quantité générale et 1,2 B dans le sac. Ces nombres illustrent la distinction des sources ; ils ne sont pas des valeurs par défaut à coder.
- Les autres valeurs de l'exemple (bois, acier et ressources associées) doivent suivre le même modèle, sans inventer de données lorsque la capture OCR ne les fournit pas.
- Conserver les quantités séparées par profil de joueur et respecter les confirmations manuelles ainsi que les règles OCR existantes.

### Suite visuelle de l'application
- Reprendre la finition du tableau de bord selon la direction visuelle validée : moderne, plus lumineux et soigné, raccourcis colorés, bannière Coach plus compacte.
- Harmoniser les sous-menus avec le tableau de bord et les thèmes saisonniers déjà prévus.
- Vérifier les sept langues de l'interface (FR, EN, DE, TR, RU, ZH, IT) pour les nouveaux libellés.
- Faire valider le rendu réel du tableau de bord avant la préparation de la version finale.

### Icône APK / lanceur
- Garder l'icône de lancement comme tâche de finition tardive, après les écrans, les tests et la validation visuelle.
- Préparer les déclinaisons Android nécessaires (tailles/densités et adaptive icon) puis vérifier l'affichage sur appareil.
- Ne pas produire ni annoncer d'APK final avant la validation des tests et du visuel.

Statut : exigences et ordre de travail consignés ; aucune implémentation de ces éléments visuels ni génération d'icône/APK n'est déclarée dans cet addendum.


## Addendum L — cloud sync refuses a snapshot older than its durable queued marker

A concurrency audit of `CloudProfileAutoSyncWorker` found a gap before the existing in-flight claim protection. The worker prepared a profile payload under the storage lock, released that lock, then unconditionally wrote `SYNCING`. If a newer local edit committed and wrote `QUEUED` in that interval, the worker could overwrite the newer marker and upload the older payload. The later claim timestamp check only protected edits occurring after the unconditional `SYNCING` write.

Correction:
- The worker now captures the account-scoped status timestamp together with each eligible profile snapshot.
- `CloudProfileSyncStatusStore.claimQueuedIfUnchanged` atomically verifies that the current status is still the exact observed status (including the absent-status first-upload case) and that it is still `QUEUED` when present.
- Only then does it durably transition to `SYNCING`. A stale snapshot is skipped; the newer queued edit remains available for a subsequent worker run.
- Existing final ownership check and remote compare-and-swap remain in place.

Regression tests:
- `queuedSnapshotClaimRejectsNewerEditAndPreservesItsQueuedMarker`
- `queuedSnapshotClaimAtomicallyTransitionsOnlyTheObservedStatusToSyncing`
- `firstSyncClaimFailsIfAQueuedEditAppearsAfterSnapshotWasPrepared`
- `workerClaimsOnlyTheStatusObservedWithItsPreparedSnapshot`

Validation is static/code-review only. Android unit tests, Gradle build, lint, emulator checks and APK generation were not run in this lot.


## Addendum M — inventaire : audit du modèle avant ajout des quantités « sac »

Un contrôle du code existant confirme que l’écran `ResourcesScreen` affiche actuellement une seule quantité par ressource (`ResourceRecord.quantiteTexte`). Le modèle `ResourceRecord` ne distingue pas encore la quantité générale de la quantité « dans le sac », et le parseur OCR construit les enregistrements à partir d’une seule valeur détectée.

Conséquence : la nouvelle présentation à deux colonnes ne doit pas être maquettée en dupliquant cette valeur, ni en traitant une valeur absente comme zéro. Ce serait trompeur pour le Coach et les calculateurs.

Travail nécessaire avant implémentation :
- introduire deux champs explicitement séparés dans le modèle de ressource, avec compatibilité de désérialisation des anciens profils ;
- router les valeurs OCR selon leur zone/contexte (quantité générale vs « Dans votre sac ») et préserver les deux valeurs indépendamment ;
- garder les états « non détecté », « incertain » et « confirmé » distincts pour chaque quantité ;
- adapter les fusions OCR, l’autosave, la sauvegarde ZIP, la synchronisation cloud et les tests de profil pour éviter qu’une valeur remplace l’autre ;
- afficher les deux valeurs dans l’inventaire, avec libellés traduits FR/EN/DE/TR/RU/ZH/IT.

Aucune modification de schéma ni d’interface n’est déclarée dans cet addendum : il documente le point de départ réel et les protections nécessaires avant une implémentation sûre.


## Addendum N — monotonic cloud sync claims are covered under a frozen clock

A focused follow-up audit of the new cloud snapshot compare-and-claim path confirmed that `CloudProfileSyncStatusStore.write` advances timestamps with `maxOf(clock(), previousUpdatedAt + 1)`. This prevents two successive QUEUED/SYNCING transitions from sharing a claim timestamp even when the device clock does not advance during the same millisecond.

Added regression test `statusWritesRemainStrictlyMonotonicWhenClockDoesNotAdvance`: it freezes the injected clock, writes QUEUED twice and then SYNCING, and verifies strict timestamp growth at each transition. This protects the compare-and-claim invariant from accidental future simplification.

Validation: test source added and statically reviewed; Android tests/build/lint/emulator/APK not run.


## Addendum O — recovery of abandoned cloud sync claims in the worker

The account-pinned worker now recovers an account-owned profile whose durable status remained SYNCING for at least 15 minutes before deciding which snapshots to prepare. This closes the gap where a process could stop after claiming a profile and the next login-triggered worker would otherwise ignore it until the cloud backup screen was opened.

The recovery runs under the existing shared storage lock and uses the account-scoped status store. The worker then rereads the status and only prepares the profile if it is now QUEUED; the existing exact-timestamp claim still prevents a stale payload from being uploaded over a newer edit. The backup screen's recovery remains as an additional visible-session path.

Regression test added: workerRecoversAbandonedSyncingClaimsWithoutOpeningBackupScreen.

Validation: source and wiring test added and statically reviewed. Android unit tests, Gradle build, lint, emulator checks and APK generation were not run.
