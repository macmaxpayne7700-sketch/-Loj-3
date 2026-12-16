# Groupe 2733–2752 — fiabilité de la file de captures

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Travail réalisé

Le groupe traite la protection de la file locale d'analyse avant la reprise des travaux de transfert cloud.

- `LandsOfJailApp.kt` : ajout d'une limite de 1 048 576 caractères à la lecture des files d'analyse persistées. Une file plus grande est refusée avant la construction du `JSONArray`, afin d'éviter une seconde allocation mémoire disproportionnée.
- La valeur originale de `queue_<profil>` reste intacte. La quarantaine ajoutée est un petit objet de diagnostic (raison + longueur), sans dupliquer la chaîne complète.
- La quarantaine continue de déclencher le garde-fou de sauvegarde ZIP : l'état douteux ne peut pas être omis silencieusement lors d'un export ou d'une restauration.
- `CaptureAnalysisQueueStoreTest.kt` : deux tests ajoutés : rejet d'une file surdimensionnée avec préservation exacte de l'original, et non-écrasement d'une quarantaine antérieure.
- `CLOUD_BACKUP_AUDIT.md` mis à jour.

## Validation et limites

- Tests ajoutés mais **non exécutés**.
- Aucun test global, build, compilation, lint, GitHub Actions ou APK lancé, conformément à l'ordre de travail.
- Ce correctif protège la lecture locale de la file ; il ne raccorde pas l'outbox au Worker et ne change aucun chemin réseau.
- Aucune capture réelle, file utilisateur, profil, compte, session ou donnée Supabase modifiée ou supprimée.
- La chaîne source est déjà matérialisée par SharedPreferences ; la limite empêche surtout la création d'un second graphe JSON volumineux.
- `main` reste inchangée.

## Lots

Groupe de suivi 2733–2752 (20 lots de registre ; correctif de production ciblé et tests de non-régression associés).
