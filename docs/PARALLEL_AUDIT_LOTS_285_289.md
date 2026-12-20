# Lots 285 à 289 — inbox de partage et archive ZIP

Branche : `android/rebuild-from-main`
Commit de code : `b44b8779309c03f0dc51731f42515a6736ef84be`
Fichiers contrôlés : `MainActivity.kt`, `LandsOfJailApp.kt`, `PlayerProfileBackupArchive.kt`, `MainActivityStorageFailureTest.kt`.
Audit statique et correction de code ; aucun test/build/Actions/APK exécuté.

## Lot 285 — commit durable de l'inbox de partage
**FAIT — CODE MODIFIÉ, NON EXÉCUTÉ.**

Avant correction, `MainActivity.handleShareIntent()` ignorait le booléen retourné par `SharedPreferences.commit()`, puis publiait quand même la nouvelle liste dans l'état Compose.

Correction commit `b44b8779309c03f0dc51731f42515a6736ef84be` :
- le résultat de `commit()` est maintenant contrôlé ;
- les nouveaux URI ne sont transmis à l'interface que si l'inbox est durablement écrite ;
- si le commit échoue, l'ancien état mémoire reste inchangé et un Toast demande de repartager les captures ;
- aucun URI déjà enregistré n'est supprimé par ce chemin.

Limite explicitement conservée : les grants URI persistables restent best-effort. Si le stockage est en échec, la nouvelle capture n'est pas acceptée dans la file et l'utilisateur doit la repartager après résolution. Cette correction ne remplace pas un test de panne sur appareil.

## Lot 286 — preuve de durabilité de la file d'analyse
**GARDE-FOU PRÉSENT, TESTS DE PANNE À FAIRE.**

`LandsOfJailApp` met en file les URI, recharge la file depuis SharedPreferences, puis vérifie que chaque URI source est présente dans une entrée durable avant d'appeler `onConsumeSharedUris()`. Si la vérification échoue, les URI restent affichées pour réessai.

À valider : commit=false pendant staging, copie fichier réussie mais commit queue échoué, arrêt forcé entre staging et commit, et reprise après redémarrage.

## Lot 287 — export ZIP : allocation mémoire
**À FAIRE — RISQUE CONFIRMÉ.**

`PlayerProfileBackupArchive.export()` charge les images dans `ImageBytes(ByteArray)`, garde une map d'images, construit ensuite une map complète `Map<String, ByteArray>` pour les entrées, puis écrit le ZIP. Les plafonds (160 Mio archive, 32 Mio/image, 1 000 images) limitent la taille mais ne suppriment pas les pics de mémoire.

Correction future : fichiers temporaires d'images validés par SHA-256, puis flux par blocs vers `ZipOutputStream`, sans garder toutes les images en RAM. Garder déduplication, limites, hash, manifeste et écriture atomique.

## Lot 288 — import ZIP : allocations mémoire
**À FAIRE — RISQUE CONFIRMÉ.**

L'import valide les entrées et leur central directory, mais `readZipEntries()` retourne `Map<String, ByteArray>` et lit chaque entrée dans un `ByteArrayOutputStream`. Les images et métadonnées sont donc toutes gardées en mémoire avant extraction/restauration.

Correction future : validation en deux phases, extraction des images vers fichiers temporaires bornés, hash et taille vérifiés, puis publication atomique des profils seulement après validation complète. Préserver le rollback et les images en cas d'échec.

## Lot 289 — tests ciblés
**NON EXÉCUTÉ.**

Le test existant `MainActivityStorageFailureTest` couvre les erreurs fatales et les grants URI facultatifs, mais pas le résultat `commit()` de l'inbox. Ajouter des tests ciblés commit=true/false, vérification de non-publication en cas d'échec et conservation de l'ancien état. Les tests instrumentés devront simuler arrêt/reprise sur appareil.

## Prochaine vague
- 290–294 : inventaire consolidé des fonctions prêtes, incomplètes et bloquées.
- 295–299 : spécification technique du ZIP streaming et des tests de panne.
- 300–304 : correction Alliance contre réponses asynchrones obsolètes.

Aucune donnée joueur ou Supabase modifiée, aucun fichier de capture supprimé, aucun test/build/Actions/APK exécuté. `main` intacte. Lots K et N réservés à la fin.
