# Lots 340–344 — limites physiques ZIP et reprise de l'import

Branche : `android/rebuild-from-main`.

Audit statique du chemin d'import/export ZIP après le passage des images en flux. Aucun build, test, workflow GitHub Actions ou APK lancé.

## Lot 340 — taille physique de l'archive source

- **FAIT / CONFIRMÉ** : la source ZIP complète est copiée vers un fichier temporaire privé du cache avant l'analyse ZIP.
- **FAIT / GARDE-FOU** : `MaxBytesInputStream` limite les octets physiques lus à 160 Mio, y compris les octets après la dernière entrée ZIP.
- **FAIT / GARDE-FOU** : les opérations `skip()` sont comptabilisées ; `mark/reset` ne peut pas désynchroniser le compteur.
- **TESTS AJOUTÉS, NON EXÉCUTÉS** : limite exacte, dépassement d'un octet, contournement par `skip()`, refus de `reset()`.

## Lot 341 — cohérence du conteneur ZIP

- **FAIT / CONFIRMÉ** : `ZipFile` valide la présence du répertoire central avant le parcours des en-têtes locaux.
- **FAIT / GARDE-FOU** : le nombre d'entrées est borné, les noms centraux sont uniques, les chemins absolus, segments contenant `..`, séparateurs inverses et dossiers sont rejetés.
- **FAIT / GARDE-FOU** : l'ensemble des noms du flux local doit correspondre exactement à l'ensemble des noms du répertoire central.
- **FAIT / GARDE-FOU** : seules les entrées attendues (`manifest.json`, `profiles.json`, images SHA-256) sont acceptées.

## Lot 342 — staging des images importées

- **FAIT / CONFIRMÉ** : les images sont décompressées vers des fichiers temporaires privés en blocs de 8 Kio ; elles ne sont pas conservées en `ByteArray`.
- **FAIT / GARDE-FOU** : limite de 32 Mio par image, 1 000 images maximum et 160 Mio de contenu décompressé au total ; manifeste limité à 1 Mio et données de profils à 16 Mio.
- **FAIT / GARDE-FOU** : SHA-256 calculé pendant l'écriture et flush durable des fichiers temporaires.
- **FAIT / GARDE-FOU** : les fichiers temporaires d'image sont supprimés si le staging échoue ; après lecture complète, `entries.cleanup()` les supprime dans le `finally` de l'import.

## Lot 343 — publication et récupération des images restaurées

- **FAIT / CONFIRMÉ** : une image absente du stockage final est copiée vers un fichier temporaire, synchronisée avec `fd.sync()`, re-hachée puis publiée par renommage.
- **FAIT / GARDE-FOU** : les préférences des profils ne sont remplacées qu'après validation des références d'images ; l'échec du commit déclenche le retour arrière.
- **FAIT / GARDE-FOU** : si le retour arrière échoue, les images nouvellement publiées sont conservées par sécurité.
- **FAIT / GARDE-FOU** : le nettoyage au démarrage supprime les fichiers temporaires identifiés exactement et les images finales non référencées. Si les préférences sont illisibles ou mal typées, il s'arrête sans supprimer les images potentiellement référencées.
- **À FAIRE** : essais instrumentés d'arrêt brutal pendant staging, copie, renommage et commit, puis reprise sur appareil réel.

## Lot 344 — tests de la limite physique

- **FAIT / TESTS AJOUTÉS, NON EXÉCUTÉS** :
  - accepte exactement la limite autorisée ;
  - rejette le premier octet au-delà de la limite ;
  - empêche `skip()` de dépasser silencieusement la limite ;
  - refuse `reset()` et désactive `markSupported()`.
- **NON VÉRIFIÉ PAR EXÉCUTION** : compilation Kotlin, exécution Robolectric, import/export sur téléphone et tablette.
- **RÉSERVÉ À K** : exécution des tests et compilation finale ; **N reste réservé** selon le plan de validation.

## Bilan

- **FAIT / AUDITÉ** : bornage physique de la source ZIP, validation du conteneur et concordance central/local, staging image en flux, vérification SHA-256, publication durable et stratégie de nettoyage/retour arrière.
- **FAIT / ÉCRIT NON EXÉCUTÉ** : quatre tests unitaires ciblant les limites physiques du flux.
- **À FAIRE** : tests de panne/reprise sur appareils réels et validation complète K/N.
- Aucun profil, archive utilisateur, capture source, compte, secret, token ou donnée distante Supabase modifié/supprimé.
- `main` reste intacte ; aucun workflow Actions ni APK déclenché.
