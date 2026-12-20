# Correctif — lots 3853–3872

Branche : `android/rebuild-from-main`

## Périmètre
Coach IA — résolution des niveaux de bâtiments dans les profils persistés/importés.

## Défauts constatés
Les stocks du profil normalisaient déjà les suffixes localisés des observations importées avant de les transmettre au résolveur. La lecture des niveaux (`confirmedLevel`) ne faisait pas cette normalisation : une observation telle que `progression:level:Bureau du directeur` pouvait donc rester invisible lors d'une demande portant sur `warden_office`.

Les observations de niveau introduites par l'API du profil ne vérifiaient pas non plus que le suffixe identifiait un bâtiment non vide.

## Corrections
- Canonicalisation du suffixe bâtiment des observations `progression:level:` avant résolution.
- Regroupement des alias sous une clé canonique commune, de sorte que les règles du résolveur s'appliquent aussi aux conflits à horodatage égal et aux priorités de saisie manuelle.
- Rejet à la frontière du modèle des observations de niveau dont l'identifiant de bâtiment est vide après canonicalisation.
- Les observations originales ne sont pas supprimées ni réécrites dans l'historique persistant ; seules des copies normalisées sont présentées au résolveur.

## Tests ajoutés
- Une observation importée en français du Bureau du directeur est retrouvée via `warden_office` et via son alias.
- Deux alias contradictoires au même horodatage restent inconnus (pas de choix arbitraire).
- Une observation de niveau sans identifiant de bâtiment est rejetée.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionPlayerProfile.kt`
- `android/app/src/test/java/com/landsofjail/assistant/model/ProgressionPlayerProfileTest.kt`

## Validation différée et sécurité
- Tests ajoutés mais non exécutés conformément à la consigne de différer la validation globale.
- Aucun test, compilation, lint, build, APK ou workflow GitHub Actions lancé.
- Aucune donnée utilisateur, profil, capture, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- `main` n'a pas été modifiée.
