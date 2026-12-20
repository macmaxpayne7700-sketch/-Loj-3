# Groupe 4093–4112 — restauration cloud et isolation des données Coach

## Périmètre audité

- Plan de restauration cloud : `CloudGameAccountProfilePayload.kt`.
- Application atomique des profils récupérés : `LandsOfJailApp.kt`, fonction `restoreMissingCloudProfiles`.
- Migration des données Coach : `ProgressionProfileMigration.kt`.
- Import ZIP : `PlayerProfileBackupArchive.kt`.
- Validateur de payload cloud et tests de planification/restauration.

## Défaut confirmé

Les anciennes lignes cloud sont toujours acceptées pour compatibilité lorsqu'elles contiennent directement un `SavedPlayerProfile`, sans enveloppe versionnée et sans `progressionProfile`.

Lors de la restauration groupée, le code ajoutait bien le profil et ne remplaçait aucun profil local existant. En revanche, lorsque `payload.progressionProfile == null`, il ne modifiait pas les préférences Coach locales correspondant à cet identifiant et ne posait pas le marqueur de migration.

Un ancien profil local supprimé peut laisser derrière lui :
- `progression_profile_<id>` dans les préférences actuelles;
- le magasin historique DataStore `progression_profile_<id>`;
- un marqueur de migration absent ou faux.

Si une ancienne ligne cloud réintroduit ensuite ce même identifiant sans progression Coach, les anciennes données pourraient être reprises lors du chargement du Coach et apparaître sur le profil restauré. Cela viole l'isolation attendue entre profils.

L'import ZIP possédait déjà une protection analogue pour les sauvegardes sans données Coach; le chemin de restauration cloud n'avait pas la même garantie.

## Correctif enregistré

Dans `restoreMissingCloudProfiles`, chaque profil récupéré traite désormais explicitement les deux cas dans le même `SharedPreferences.Editor` que l'ajout du profil et l'affectation de propriété :

- Avec progression cloud : validation de la correspondance d'identifiant, écriture de la progression encodée et marqueur de migration à `true`.
- Sans progression cloud (ancienne ligne) : suppression de la préférence Coach de destination et marqueur de migration à `true`. Le marqueur empêche le chargement ultérieur de réimporter un ancien DataStore local.

La mise à jour reste dans le commit atomique qui enregistre profils, profil actif, données Coach et registre de propriété. Les magasins historiques ne sont pas supprimés. Les profils déjà présents ne sont ni remplacés ni fusionnés.

## Test de régression ajouté

Dans `CloudProfileAutoSyncWorkerWiringTest.kt` :
- `cloudRestoreClearsOrphanedCoachStateWhenLegacyRowHasNoProgression`

Ce test statique vérifie que le chemin de restauration :
- conserve l'écriture de la progression lorsque le payload la fournit;
- efface la préférence Coach orpheline lorsqu'elle est absente;
- pose le marqueur de migration dans la même branche de restauration.

Le test est écrit mais non exécuté, conformément au calendrier global.

## Autres contrôles réalisés

- Les lignes cloud étrangères, dupliquées, mal formées, trop volumineuses ou dont l'identifiant/nom ne correspond pas au payload sont rejetées.
- La restauration cloud reste additive et plafonnée à 100 profils.
- Le propriétaire de chaque profil ajouté est vérifié puis enregistré dans le même commit.
- La progression incluse doit correspondre à l'identifiant du profil et passer le validateur.
- L'import ZIP vérifie les empreintes, les chemins, les tailles, les captures référencées et restaure les préférences avec rollback.
- Les fichiers images sont publiés après vérification de leur empreinte; les captures non référencées ne sont pas utilisées pour reconstruire les analyses.
- Les données d'authentification restent exclues des archives.

## Vérifications différées

Aucun test, lint, compilation, build, APK ou workflow GitHub Actions n'a été lancé. Les essais seront exécutés après la fin des audits, comme demandé.
