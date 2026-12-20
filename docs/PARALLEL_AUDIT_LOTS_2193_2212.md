# Lots 2193–2212 — verrou OS sur toutes les opérations publiques

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Périmètre : `CloudProfilePendingSnapshotStore.kt` et ses tests Robolectric.

## Constat
L'inspection du code réel a montré un écart entre la documentation et l'implémentation : `writeNext()` utilisait `withStoreLock()`, mais les méthodes publiques `write()`, `read()` et `acknowledgeIfGeneration()` utilisaient directement le verrou JVM. Elles ne prenaient donc pas le verrou fichier OS lorsqu'elles étaient appelées indépendamment.

## Correctif
- Les méthodes publiques `write()`, `read()` et `acknowledgeIfGeneration()` utilisent désormais `withStoreLock()`, comme `writeNext()`.
- Les appels imbriqués sont sûrs dans le même thread : le `ReentrantLock` partagé détecte une réentrance et évite de tenter un second `FileChannel.lock()` sur le même fichier.
- Le verrou OS reste attaché à un fichier stable par couple compte/profil ; ce fichier ne doit jamais être supprimé pendant que des opérations peuvent être actives.

## Régression couverte
Ajout de `directStoreOperationsAcquireTheOsLock()` : le test appelle les trois opérations directement et vérifie la création/conservation du fichier .lock. Il complète les tests existants de sérialisation entre instances et de génération monotone.

## Limites et validation
- Le test vérifie la présence du fichier de verrouillage, pas une contention entre deux processus Android distincts.
- Tests écrits, non exécutés conformément à la consigne de différer la validation globale.
- Aucun build, lint, GitHub Actions ou APK.
- Aucun profil, compte, session, sauvegarde ou donnée Supabase modifié.
- `main` reste inchangée.

## Lots couverts
- 2193–2198 : audit des chemins d'entrée et constat du contournement.
- 2199–2204 : application du verrou OS aux opérations directes.
- 2205–2208 : test de non-régression pour write/read/ack.
- 2209–2212 : documentation, limites et vérification de périmètre.
