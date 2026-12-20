# Audit parallèle — lots 3513–3532

## Périmètre
Durcissement du nettoyage des sources de capture orphelines après finalisation MediaProjection. Branche : `android/rebuild-from-main`.

## Défaut confirmé
`OrphanedCaptureSourceCleanup.deleteUnreferenced()` calculait le seuil de suppression par `nowMillis - maxAgeMillis`. Avec une horloge injectée proche de `Long.MIN_VALUE`, la soustraction pouvait déborder et devenir positive, ce qui rendait un fichier dont l'horodatage est ancien au sens numérique mais non éligible selon l'horloge donnée, supprimable à tort.

## Correction
- Calcul du seuil saturé à `Long.MIN_VALUE` en cas d'underflow.
- Horodatage du fichier vérifié explicitement : strictement positif et strictement inférieur au seuil.
- Les autres garde-fous restent en place : nom de fichier généré, chemin canonique du répertoire, exclusion des chemins référencés par la boîte de réception et abstention si l'inbox est corrompue.

## Test ajouté
`clockUnderflowDoesNotDeleteOrphanedCaptureSource` simule une horloge proche de `Long.MIN_VALUE`, un âge maximal de 2 000 ms et un fichier présent. Il vérifie que le compteur de suppressions reste à zéro et que le fichier est conservé.

## Commits
- Correctif : `c633bb583670f3bc7e948106bf15d234dad80e82`
- Test : `214e8bc8f272079cb48733226ed40fb2ce967ac8`

## Validation différée
Test ajouté mais non exécuté. Aucun build, lint, compilation, APK ou workflow Actions lancé. Aucune capture réelle, donnée utilisateur, profil, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé. `main` reste intacte.

## À reprendre
La campagne finale devra tester les changements d'horloge, les permissions disque, les courses avec l'écriture de la boîte de réception et les scénarios de récupération après arrêt brutal.
