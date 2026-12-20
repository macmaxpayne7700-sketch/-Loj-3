# Lots 3733–3752 — validation des URI de captures

## Défaut confirmé
Le parseur `CaptureInboxValueParser.isValidFileUri` comparait le schéma URI avec `== "file"`. La syntaxe URI définit les noms de schéma sans distinction de casse ; une URI telle que `FILE:///...` était donc rejetée à tort.

## Correction
- Comparaison du schéma `file` avec `equals(ignoreCase = true)`.
- Les contrôles existants restent inchangés : URI absolue et hiérarchique, sans autorité, query ni fragment, chemin absolu sans caractères de contrôle.
- Ajout d'un test couvrant `file`, `FILE` et `FiLe`.

## Fichiers
- `android/app/src/main/java/com/landsofjail/assistant/capture/CaptureInboxValueParser.kt`
- `android/app/src/test/java/com/landsofjail/assistant/capture/CaptureInboxValueParserTest.kt`

## Validation et limites
Les fichiers ont été enregistrés sur `android/rebuild-from-main` et relus après écriture. Le test a été ajouté mais n'a pas été exécuté, conformément à la consigne de différer les validations globales. Aucun build, compilation, lint, APK ou workflow Actions n'a été lancé. Aucune capture réelle, donnée utilisateur, profil, compte, session, jeton ou donnée Supabase n'a été modifié ou supprimé. `main` et les branches historiques restent intactes.
