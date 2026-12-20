# Groupe 2753–2772 — écriture bornée de la file de captures

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Travail réalisé

Le groupe complète la protection introduite dans le lot précédent : la file ne doit pas seulement être bornée à la lecture, mais aussi au moment où elle est créée ou mise à jour.

- `LandsOfJailApp.kt` : `persistAnalysisQueue()` calcule avant toute construction de `JSONArray` une borne supérieure prudente de la taille sérialisée. Les champs texte sont comptés avec un facteur d'échappement conservateur et une marge structurelle par entrée.
- Si la borne dépasse 1 048 576 caractères, la méthode retourne `false` avant la sérialisation et avant le commit SharedPreferences. Le snapshot antérieur reste donc intact.
- La borne d'écriture est cohérente avec la borne de lecture du groupe 2733–2752.
- `CaptureAnalysisQueueStoreTest.kt` : deux tests ajoutés : rejet d'une écriture surdimensionnée sans remplacer la file précédente, et acceptation d'une petite file valide.
- `CLOUD_BACKUP_AUDIT.md` mis à jour.

## Validation et limites

- Tests ajoutés mais **non exécutés**.
- Aucun test global, build, compilation, lint, GitHub Actions ou APK lancé.
- Aucun changement réseau, outbox ou Worker.
- Aucune capture réelle, file utilisateur, profil, compte, session ou donnée Supabase modifiée ou supprimée.
- `main` reste inchangée.

## Lots

Groupe de suivi 2753–2772 (20 lots de registre ; correctif de production ciblé et tests de non-régression associés).
