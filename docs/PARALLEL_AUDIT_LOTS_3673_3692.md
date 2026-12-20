# Audit parallèle — lots 3673–3692

## Correctif : nettoyage des images d'analyse orphelines

Fichiers concernés :
- `OrphanedAnalysisCaptureCleanup.kt`
- `OrphanedAnalysisCaptureCleanupTest.kt`

### Défaut confirmé
Le nettoyage des images temporaires d'analyse calculait son seuil d'ancienneté avec `nowMillis - maxAgeMillis` sans protéger la soustraction contre un underflow de `Long`. Une horloge invalide ou extrême pouvait produire un seuil positif incohérent et rendre éligibles des fichiers qui ne devaient pas être supprimés.

Le nettoyage des captures MediaProjection disposait déjà d'une protection similaire ; le chemin des images d'analyse ne l'avait pas.

### Correction
- Saturation du seuil à `Long.MIN_VALUE` si la soustraction sous-déborde.
- Abandon complet du nettoyage lorsque le seuil est saturé.
- Exigence d'un horodatage de fichier strictement positif avant toute suppression.
- Conservation de la validation des noms UUID, des chemins canoniques et des références des profils/files d'attente.
- Aucune modification des images référencées ni des files d'attente.

### Non-régression
Ajout de `clockUnderflowDoesNotDeleteOrphanedAnalysisCapture`, qui simule une horloge proche de `Long.MIN_VALUE` et vérifie que l'image reste présente et que le compteur de suppression reste nul.

Test écrit mais non exécuté.

## Validation différée
Code et test enregistrés sur `android/rebuild-from-main`, puis relus. Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucune donnée utilisateur, capture réelle, profil, compte ou donnée Supabase modifiée ou supprimée. `main` et les branches historiques restent intactes.
