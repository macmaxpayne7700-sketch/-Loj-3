# Groupe 3293–3312 — robustesse de copie des images de sauvegarde

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Constat
Le helper `copyImageStreamToFile()` utilisait une boucle de lecture en bloc qui ne progressait pas si un flux personnalisé renvoyait zéro octet pour une demande non vide. Le calcul de taille ajoutait aussi le nombre d'octets avant de vérifier la limite.

## Correctif
- Lecture unitaire de secours en cas de lecture en bloc sans progression.
- Vérification `count <= maxBytes - total` avant addition, sans risque de débordement.
- SHA-256 et écriture disque alimentés de façon identique pour les lectures en bloc et unitaires.
- Le comportement de suppression du fichier partiel en cas d'échec est conservé.

## Tests de non-régression ajoutés (non exécutés)
- Le flux renvoie zéro sur sa première lecture en bloc puis fournit les octets : taille, SHA-256 et contenu vérifiés.
- Dépassement de la limite après lecture unitaire : échec et suppression du fichier partiel.

## État
- Code et tests enregistrés sur `android/rebuild-from-main`.
- Aucun test, build, lint, compilation, APK ou workflow Actions lancé.
- Aucune donnée utilisateur ou distante touchée.
- `main` reste intacte.
