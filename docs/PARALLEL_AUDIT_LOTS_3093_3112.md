# Groupe 3093–3112 — statuts cloud et outbox

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Registre maître : [Issue #5](https://github.com/macmaxpayne7700-sketch/-Loj-3/issues/5)

## Résultat

Correction d'un défaut de validation dans `CloudProfileSyncStatusStore.parse()`.

Le parseur utilisait `JSONObject.optString("message", "")`. Cette méthode peut convertir des valeurs JSON qui ne sont pas des chaînes (nombre, tableau ou objet) en texte. Un statut local mal formé pouvait ainsi être accepté et présenté comme valide.

Le parseur exige désormais une vraie chaîne lorsque `message` est présent. Un champ absent reste accepté comme chaîne vide pour préserver la compatibilité des anciens statuts. Les valeurs `null`, numériques, tableaux et objets sont rejetées. Les données invalides restent conservées dans les préférences pour diagnostic.

## Revue parallèle

- Vérification des statuts scoped par profil et compte.
- Vérification du chemin de migration de l'ancien statut profil-only.
- Relecture de la récupération des marqueurs `SYNCING` abandonnés.
- Relecture statique du Worker et de l'outbox : générations persistantes, accusé durable avant suppression et verrou OS.
- Maintien de la séparation entre autosauvegarde du profil actif et synchronisation des profils secondaires. Aucun raccordement de l'outbox au profil actif n'a été activé.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStoreTest.kt`
- `docs/CLOUD_BACKUP_AUDIT.md`

## Test ajouté

`malformedStatusMessageTypesFailClosedAndRemainAvailableForDiagnosis()` couvre message numérique, tableau, objet et null ; il vérifie aussi que le texte invalide est conservé.

**Test écrit mais non exécuté.** Aucun build, compilation, lint, test global, workflow Actions ou APK lancé.

## Protection des données et limites

Aucun profil, statut réel, archive, capture, compte, session, jeton ou donnée Supabase n'a été modifié ou supprimé. `main` n'a pas été modifiée. La validation globale et les essais sur appareil restent différés jusqu'au chantier K.
