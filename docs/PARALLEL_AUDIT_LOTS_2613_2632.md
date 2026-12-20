# Groupe 2613–2632 — validation des références de captures avant nettoyage

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Correctif réalisé

- Extraction de la validation stricte des URI `file:` dans `CaptureInboxValueParser.isValidFileUri()`, désormais réutilisée par les différents chemins de conservation/nettoyage.
- Le validateur exige une URI absolue et hiérarchique, sans autorité distante, query, fragment ni caractère de contrôle, avec un chemin absolu.
- `OrphanedCaptureSourceCleanup` applique explicitement ce contrôle avant de convertir une référence de la boîte de captures en chemin local.
- Ajout de `collectQueuedAnalysisImagePaths()` pour valider chaque ligne de la file d'analyses avant de protéger les fichiers référencés. Une ligne invalide, ambiguë, distante, décorée, absente ou située hors du répertoire privé fait échouer la collecte et interrompt le nettoyage global.
- Les chemins canoniques et l'existence des fichiers restent contrôlés avant qu'ils soient considérés comme des références valides.

## Tests ajoutés

- `sharedFileUriValidatorRejectsAmbiguousAndDecoratedPaths()` : URI locale valide, autorité distante, query, fragment, URI relative et caractère invalide.
- `queuedImageReferencesRejectAmbiguousUrisAndPreserveCleanupSafety()` : mêmes classes de références ambiguës pour la file d'analyses, plus vérification d'une URI locale valide.
- Tests ajoutés mais **non exécutés**, conformément à la consigne de différer la validation globale.

## Périmètre et limites

- Le correctif renforce les contrôles de références avant nettoyage ; il ne modifie pas le format des captures, le flux de capture Android, l'import/export ZIP ni la synchronisation cloud.
- Aucun profil, historique d'analyse, fichier image, compte, session ou donnée Supabase n'a été modifié par ces changements de code.
- Aucun test, compilation, build, lint, GitHub Actions ou APK lancé.
- `main` reste inchangée ; modifications limitées à `android/rebuild-from-main`.

## À valider lors de la phase finale

Exécuter les tests Robolectric concernés et la suite complète, puis vérifier sur appareil la conservation d'une capture encore référencée, l'abstention face à une file corrompue et la suppression limitée aux fichiers orphelins générés et suffisamment anciens.
