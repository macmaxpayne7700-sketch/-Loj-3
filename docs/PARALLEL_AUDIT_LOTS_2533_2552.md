# Groupe de lots 2533–2552 — cohérence des images d’analyse

## Périmètre
Revue ciblée du lien entre les analyses persistées dans les profils et les images locales conservées dans le répertoire privé `analysis-captures`. Aucun profil, historique ou fichier image utilisateur n'a été modifié.

## Correction réalisée
Dans `OrphanedAnalysisCaptureCleanup.kt`, la collecte des références d'images persistées exige désormais une URI `file:` hiérarchique, sans autorité distante, sans query ni fragment, avec un chemin absolu et sans caractère de contrôle. Une référence locale ambiguë ou mal formée fait échouer prudemment la collecte (`null`), ce qui bloque le passage de nettoyage au lieu de risquer de supprimer une image encore référencée.

Les URI qui ne sont pas de schéma `file:` restent ignorées pour cette collecte, conformément au rôle de ce helper qui ne protège que les fichiers du répertoire local de staging.

## Tests ajoutés
`OrphanedAnalysisCaptureCleanupTest.kt` couvre les URI avec hôte distant, query, fragment et chemin relatif. Les tests sont ajoutés mais **non exécutés**, conformément à la consigne de différer la validation globale.

## Vérifications et limites
- Aucun build, test, lint, workflow GitHub Actions ou APK lancé.
- Aucune donnée Supabase, aucun profil, aucune capture et aucun historique utilisateur modifiés.
- La cohérence visuelle et le comportement sur appareil réel restent à valider lors de la phase finale.
