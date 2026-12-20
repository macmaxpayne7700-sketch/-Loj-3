# Lots 618 à 622 — audit parallèle du transfert complet

Branche : `android/rebuild-from-main`

## Lot 618 — preuve de présence de l'archive
**AUDITÉ — COUVERT PAR TESTS EXISTANTS, NON EXÉCUTÉS.**
`isCloudArchiveHistoryVerified` exige l'égalité du chemin, du SHA-256 et de la taille. Les tests couvrent chemin exact, empreinte différente, chemin différent, taille différente et historique vide.

## Lot 619 — reprise après arrêt du processus
**AUDITÉ — GARDE PRÉSENTE.**
`resumePendingPlayerProfileArchiveUpload` relit l'état chiffré, impose le même compte, vérifie le chemin privé, la taille et le SHA-256 du ZIP local. Il recherche d'abord une finalisation déjà présente dans Storage, puis reprend TUS. Le checkpoint et le ZIP ne sont effacés qu'après vérification de l'objet exact.

## Lot 620 — confirmation avant remplacement local
**AUDITÉ — GARDE UI PRÉSENTE.**
La restauration ZIP affiche un avertissement explicite : profils, routines et progression sur la tablette seront remplacés par l'archive ; le téléphone n'est pas touché ; l'opération ne commence qu'après confirmation.

## Lot 621 — fichier temporaire de restauration
**AUDITÉ — PROTECTION PARTIELLE.**
Le téléchargement utilise un fichier neuf du cache privé, vérifie la taille et le SHA-256 et supprime le fichier en cas d'échec. Si la garde locale refuse la restauration, l'UI supprime aussi le fichier téléchargé. La vérification de l'effacement effectif après import accepté reste à confirmer dans un essai d'appareil.

## Lot 622 — validation réelle téléphone/tablette
**À FAIRE — BLOQUANT.**
Il faut tester sur appareils réels : coupure réseau, arrêt forcé, reprise TUS, session expirée/changée, ZIP vérifié, restauration et contrôle comparatif des données. Aucun transfert n'est déclaré validé par cet audit de code.

## Exécution et périmètre
- Série documentaire/audit : aucun nouveau code ni test ajouté.
- Tests existants non exécutés ; aucun build, lint, GitHub Actions ou APK.
- Aucune donnée joueur, capture, archive cloud, secret ou migration Supabase distante modifiés.
- `main` intacte ; lots K/N et quota Actions réservés.
