# Lot 393 — conservation des images et nettoyage des captures

Date : 2026-12-14  
Branche : `android/rebuild-from-main`  
Base : `81c27c9becfb213cd2e47bb9c279759fd7666118`

## Périmètre

- `OrphanedAnalysisCaptureCleanup.kt`
- `OrphanedCaptureSourceCleanup.kt`
- `CaptureTempFileCleanup.kt`
- `PlayerProfileBackupArchive.kt`
- `LandsOfJailApp.kt` : persistance de la file, confirmation et action « Fermer la file ».

## Résultats

1. **Images d’analyses protégées par les profils.** Le nettoyeur d’images de staging lit toutes les analyses de tous les profils persistés et protège les fichiers locaux existants situés directement dans `analysis-captures`. Une analyse conservée dans un profil reste donc protégée même si son élément de file est ensuite effacé.
2. **Files en attente protégées.** Le nettoyeur ajoute aux références les fichiers de chaque file persistée. Si une entrée de file est mal formée, si son type de préférence est inattendu, si le JSON est invalide ou si un fichier référencé est absent/hors répertoire, le passage de nettoyage s’arrête sans supprimer de fichier.
3. **Quarantaine respectée.** La présence d’une clé `queue_corrupt_backup_*` suspend le nettoyage des images de staging.
4. **Nettoyage strictement limité.** Seuls les noms UUID et extensions autorisés, dans le répertoire canonique privé, non référencés et âgés au-delà du seuil de rétention sont supprimés. Les fichiers récents, arbitraires et les chemins externes sont préservés.
5. **Sources MediaProjection séparées.** Les JPEG finalisés du répertoire `captures` sont protégés par les URI de toutes les inbox de profils. Les inbox corrompues suspendent le nettoyage. Seuls les fichiers au nom `capture_<timestamp>_<nonce>.jpg` non référencés et anciens sont candidats.
6. **Écritures temporaires séparées.** Le nettoyeur des fichiers `.tmp` ne touche pas aux JPEG finaux. Il se limite aux fichiers `capture_*.tmp` anciens et situés directement dans le répertoire canonique.
7. **Images restaurées par ZIP.** Le nettoyage de `PlayerProfileBackupArchive` est sérialisé par `BackupStorageCoordinator.withExclusive`. Il conserve les images SHA-256 encore référencées dans les profils et abandonne le nettoyage si le snapshot des profils ne peut pas être décodé.
8. **Effacement de file sans effacement d’historique.** Le bouton « Fermer la file » vide uniquement la file persistée. Les analyses et leurs références d’image restent dans le profil ; les fichiers correspondants restent donc protégés.

## Conclusion initiale

Aucun défaut certain de suppression prématurée d’une image référencée n’a été établi dans le parcours inspecté. Aucun changement Kotlin n’était justifié par cet audit initial.

Les scénarios de concurrence extrême entre confirmation, nettoyage et effacement de file, ainsi que les tests d’intégration de restauration, restent à valider dans le groupe K. Les tests existants de nettoyeurs ont été lus mais non exécutés.

## Addendum — vérification de la rétention 48 h (2026-12-22)

Vérification complémentaire sur la branche courante :

- `MainActivity.onCreate()` appelle bien `AnalysisImageRetentionWorker.schedule(this)` : la tâche n’est donc pas seulement définie, elle est planifiée au démarrage de l’application.
- Le worker est unique (`analysis-image-retention-48h`) et périodique, avec une cadence demandée de 12 heures. WorkManager peut décaler l’exécution selon les contraintes du système ; 48 h est le seuil d’éligibilité, pas une garantie d’effacement à la seconde près.
- Les images liées aux analyses terminées deviennent éligibles après 48 h selon `analyzedAtIso`. Avant suppression, le nettoyeur vide uniquement `imageUriString` dans le profil et valide l’écriture persistante ; les champs OCR/résultats de jeu sont conservés.
- Les images toujours référencées par une file en attente ou par un autre profil restent protégées. Les fichiers source MediaProjection orphelins et les fichiers temporaires utilisent également un seuil de 48 h basé sur leur date de modification.
- En cas de JSON corrompu, de quarantaine ou de référence ambiguë, le nettoyage s’interrompt prudemment. Le worker retente après une erreur ordinaire.
- Le test `CaptureHistoryPrivacyTest` confirme qu’aucune destination d’historique OCR n’est déclarée dans la navigation racine. Il s’agit d’un test statique ciblé, pas d’une inspection exhaustive de chaque pixel ou écran.
- Les captures sont copiées dans `filesDir/analysis-captures`, stockage privé de l’application. Les URI cloud ne sont pas réutilisées comme chemins d’image locaux lors d’une restauration.

**Clarification de la règle :** les fichiers images de capture sont temporaires et soumis à la rétention de 48 h ; les données OCR structurées utiles au Coach (ressources, niveaux, héros, robots et résultats validés) restent des données de profil, pas un album d’images. Aucun écran d’historique des captures ne doit les exposer sous forme de galerie ou de journal de captures.

**Limites restantes :** cadence WorkManager réelle et suppression sur appareil devront être confirmées par un test instrumenté/appareil. Les tests unitaires listés dans le dépôt n’ont pas été exécutés pendant cet audit.

## Impact

- Aucun code applicatif modifié dans ce lot d’audit.
- Aucun test, lint, build Gradle, workflow Actions ou APK lancé.
- Aucune donnée utilisateur modifiée.
- Aucune intervention Supabase.
- Branche `main` non touchée.


## Addendum — course de sauvegarde concurrente corrigé (2026-12-22)

L'audit a identifié une course précise : une sauvegarde Compose pouvait capturer un snapshot contenant une ancienne URI, attendre le verrou pendant que le worker effaçait cette URI et supprimait le fichier, puis réécrire le snapshot périmé après la fin du nettoyage.

Correction appliquée :

- Ajout de `preserveRetainedAnalysisImagePointers` dans `GameModels.kt`.
- Juste avant la sauvegarde, sous le verrou exclusif, le code relit les profils durables.
- Si le même profil et le même identifiant d'analyse portent déjà une URI vide dans les données durables, cette suppression (tombstone de rétention) prévaut sur l'ancien snapshot Compose.
- Les nouveaux enregistrements et les autres profils/analyses ne sont pas affectés.
- Si la lecture/désérialisation des données durables échoue, l'autosave échoue sans écraser les données existantes.

Tests ajoutés :
- `ProfileImageRetentionMergeTest` : restauration impossible d'une URI expirée, portée par profil + analyse, nouvelles captures préservées.
- `ProfileScopedDataIsolationTest` : vérifie que la fusion se fait sous le verrou avant le commit.

Commits code : `a4d495af615f405986e15cecfd457ae9146224dd`, `59808aab79e5be3d1d7cc0ba8f8289b1a0d9718d`.  
Commit test : `245c0fbeee7e18776efff0f118fea3aee4125908`.

Les tests restent à exécuter. Aucun build, workflow, aperçu PNG ou APK n'a été lancé.


## Addendum — autres écritures de profils et tombstones de rétention (2026-12-22)

La recherche des chemins qui remplacent player_profiles_v1 a révélé trois autres scénarios où un snapshot pouvait avoir été préparé avant que le worker de rétention vide une URI :

- confirmation d'une analyse OCR depuis la fenêtre de validation ;
- restauration d'un profil cloud existant ;
- association d'un profil local au compte utilisateur.

Dans ces trois parcours, le commit est désormais précédé, sous BackupStorageCoordinator.withExclusive, d'une relecture du profil durable et de preserveRetainedAnalysisImagePointers. Une URI déjà effacée par la rétention ne peut donc pas être réintroduite par le snapshot plus ancien. Les nouveaux identifiants d'analyse restent admissibles ; la protection est limitée au même profil et au même identifiant d'analyse.

La restauration groupée cloud lit déjà les profils locaux sous le verrou et force les URI des profils nouvellement ajoutés à vide. L'import ZIP, lui, restaure les fichiers archivés vérifiés et leurs nouvelles URI locales ; il invalide les autosaves en attente avant et après l'import.

Un test statique supplémentaire couvre les trois chemins corrigés dans ProfileScopedDataIsolationTest.

**État de validation :** commits réalisés, mais tests non exécutés. Aucun build Gradle, lint, workflow Actions, aperçu PNG ou APK n'a été lancé. La branche main n'a pas été modifiée.


## Addendum — migrations de démarrage et après restauration (2026-12-22)

L'audit exhaustif des autres écritures de profils a également couvert les migrations des anciennes préférences : objectifs SvS, lien cloud d'alliance, historique Gorille et migrations exécutées après une restauration ZIP.

Ces migrations pouvaient elles aussi réécrire un snapshot lu avant le nettoyage 48 h. Elles relisent maintenant les profils persistants sous le verrou exclusif et fusionnent les tombstones de rétention avant le commit. Après une migration du lien cloud post-restauration, l'état en mémoire est également réaligné sur le snapshot effectivement enregistré.

Un test statique supplémentaire vérifie les trois migrations au démarrage et les deux migrations post-restauration. Les tests restent non exécutés ; aucune validation Gradle ou sur appareil n'est revendiquée.


## Addendum — publication du snapshot OCR réellement validé (2026-12-22)

La revue de la file OCR a confirmé que le worker attend bien la confirmation de l'utilisateur avant de marquer l'élément comme terminé. La confirmation enregistre d'abord le profil et l'image ; en cas d'échec de ce commit, le signal de fin n'est pas envoyé et la capture reste à réessayer.

Un défaut plus subtil subsistait : après la fusion des tombstones de rétention, l'interface publiait encore le snapshot pré-fusion dans son état Compose. Le stockage durable était correct, mais l'état en mémoire pouvait conserver une ancienne URI. La confirmation récupère désormais le snapshot sûr uniquement si le commit SharedPreferences réussit, puis publie exactement cette version dans savedProfiles.

Deux tests statiques couvrent :
- la publication exclusive du snapshot réellement commité ;
- l'ordre commit durable du profil puis signal de fin de revue puis mise à jour de la file.

Les tests ne sont pas exécutés. Aucun build, lint, workflow, aperçu PNG ou APK n'a été lancé.
