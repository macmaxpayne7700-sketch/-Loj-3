# Lots 210 à 214 — conception vérifiable du ZIP streaming

Branche : `android/rebuild-from-main`
HEAD de départ : `0f6d5937ed9c0ae36ae08265749500c199e9f727`
Base examinée : `PlayerProfileBackupArchive.kt`, notamment `readImage`, `readArchive`, export et restauration.
Aucun code modifié dans ce lot ; aucun test/build/Actions/APK exécuté.

## Lot 210 — export image : lecture sans ByteArray complet
**ÉTAT : BESOIN CONFIRMÉ ; CONCEPTION À IMPLÉMENTER.**

`readImage()` lit chaque image entière dans un `ByteArrayOutputStream`, puis calcule SHA-256. L'export garde les images uniques en mémoire dans `imageBytes`, puis les recopie dans `entries`.

Conception sûre :
1. Lire chaque URI une seule fois vers un fichier temporaire privé, par blocs de 8 Kio ou plus.
2. Calculer simultanément taille et SHA-256 ; rejeter dès dépassement de 32 Mio/image et du budget global de 160 Mio.
3. Dédupliquer avec deux index légers URI→entrée et SHA-256→fichier temporaire ; ne conserver aucune image complète en mémoire.
4. Réécrire les URI du payload avec les références d'archive et garder les empreintes des profils sources avant réécriture.
5. Nettoyer uniquement les fichiers temporaires portant un préfixe propre à l'export.

**Invariant :** si la source change entre deux lectures, l'archive doit être abandonnée plutôt que publier une image qui ne correspond pas au manifeste.

## Lot 211 — manifeste et création ZIP
**ÉTAT : CONTRÔLES EXISTANTS À PRÉSERVER.**

Aujourd'hui le manifeste contient les SHA-256 de `profiles.json` et de chaque image ; il est écrit avant les entrées, puis l'archive complète est relue et son hash exact comparé après copie SAF.

Pour conserver ce contrat sans charger les images :
- Préparer les fichiers d'image temporaires et leurs empreintes avant la création ZIP.
- Construire le manifeste à partir des métadonnées et du JSON profil (petit et limité à 16 Mio).
- Copier les fichiers temporaires dans `ZipOutputStream` par blocs.
- Fermer le ZIP, vérifier taille finale, puis calculer son SHA-256 en streaming.
- Pour SAF, continuer à relire le document écrit et comparer l'empreinte complète avant de déclarer l'export réussi.

Ne pas publier le fichier de destination comme sauvegarde validée avant la vérification finale.

## Lot 212 — import ZIP : valider sans map d'images
**ÉTAT : LIMITATION CONFIRMÉE.**

`readArchive()` borne le flux physique, copie le ZIP dans le cache privé, vérifie le répertoire central avec `ZipFile`, compare les noms des entrées centrales et locales, rejette les chemins inattendus et les doublons. Ces protections sont importantes.

La limite mémoire vient ensuite : chaque entrée est copiée dans un `ByteArrayOutputStream` et retournée dans une map `Map<String, ByteArray>`.

Conception en deux phases :
1. Prévalidation du ZIP physique et de son répertoire central.
2. Lecture de `manifest.json` (1 Mio max) et `profiles.json` (16 Mio max) en mémoire seulement ; extraction de chaque image vers un fichier temporaire privé, en streaming avec limite 32 Mio et SHA-256 calculé pendant l'écriture.
3. Vérifier que les entrées locales et centrales sont exactement identiques, que chaque entrée est attendue, et que toutes les empreintes du manifeste correspondent.
4. N'exposer aucun chemin d'image final ni profil importé avant validation complète.

## Lot 213 — publication atomique des images et profils
**ÉTAT : GARDE-FOUS ACTUELS À PRÉSERVER.**

Le code actuel :
- écrit les images restaurées en `.tmp`, fait `fd.sync()`, vérifie SHA-256, puis renomme en `.bin` ;
- construit les profils avec URI locales ;
- remplace les préférences dans un commit ;
- restaure les anciennes valeurs si le commit échoue ;
- conserve les nouvelles images si le commit et le rollback échouent, afin d'éviter une référence cassée ;
- nettoie les fichiers non référencés seulement quand les profils peuvent être lus.

Le streaming doit garder exactement cet ordre. Il ne faut jamais remplacer les préférences avant que toutes les images soient durables et vérifiées. En cas d'échec du rollback, préserver les fichiers et demander une vérification manuelle ; ne pas tenter un nettoyage agressif.

## Lot 214 — tests de non-régression à ajouter avant refactor
**ÉTAT : À FAIRE, NON EXÉCUTÉ.**

Cas requis :
- image 0, image à la limite, image au-delà de la limite ;
- archive globale à la limite et au-delà, padding ZIP après la dernière entrée ;
- plusieurs URI identiques et URI distinctes avec mêmes octets ;
- image source modifiée entre préparation et écriture ;
- ZIP tronqué, central directory incohérent, entrée locale cachée, doublon, chemin traversal, entrée non déclarée ;
- disque plein/interruption pendant staging, écriture ZIP, extraction et rename ;
- checksum incorrect, profil absent, image référencée absente ;
- commit préférences échoué puis rollback réussi/échoué ;
- arrêt processus à chaque frontière de durabilité et reprise au redémarrage ;
- preuve que l'export et l'import ne chargent jamais toutes les images en mémoire.

Aucun refactor ne doit être fusionné sans tests de taille et de panne. Les tests ne seront exécutés qu'en phase autorisée.

## Prochaine vague parallèle
- 215–219 : renforcer les chargements Alliance contre réponses périmées, puis tests déterministes.
- 220–224 : clarifier les appels cloud de profils/routines, audit SQL départ/exclusion et succession R5.
- 225–229 : comparer les écrans et parcours de l'ancien dépôt avec la branche cible, en commençant par dashboard, héros, robots et ressources.

## Sécurité
Aucune donnée, capture, archive, secret ou compte touché. Aucun accès Supabase en écriture. `main` intacte. Lots K et N réservés à la fin.
