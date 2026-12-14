# Lots 155–159 — OCR, stabilité de capture et langues

Branche : `android/rebuild-from-main`  
Périmètre : `RussianTesseractOcr`, routage ML Kit, parser local, prétraitement image et nettoyage des captures.  
Méthode : audit statique ; tests/build non exécutés.

## Lot 155 — erreurs fatales masquées dans le moteur Tesseract russe

- **ÉCART TROUVÉ** : plusieurs `runCatching` du moteur Tesseract convertissaient toute exception en résultat vide/null. Cela pouvait masquer notamment `OutOfMemoryError`, `ThreadDeath` ou `LinkageError`, puis laisser l'application continuer comme si le moteur optionnel était simplement indisponible.
- **CORRECTIF FAIT** : ajout de `rethrowFatalTesseractFailure` et utilisation dans les trois chemins de repli : reconnaissance, copie du modèle et initialisation native. Les erreurs ordinaires restent récupérables ; les erreurs fatales remontent.
- **TEST AJOUTÉ / NON EXÉCUTÉ** : `RussianTesseractOcrFailureTest` couvre OOM, ThreadDeath, LinkageError et une erreur ordinaire.
- **À FAIRE** : vérifier sur appareil que l'échec d'un modèle facultatif reste récupérable et que les erreurs fatales interrompent bien le traitement.

## Lot 156 — langues de l'application et langues OCR

- **FAIT / CONFIRMÉ** : le sélecteur `AppLanguage` expose six langues : FR, EN, DE, TR, RU et ZH.
- **FAIT / CONFIRMÉ** : le moteur OCR route également JA et KO vers les clients ML Kit spécialisés, mais ces deux langues ne sont pas proposées dans le sélecteur. IT n'a pas de moteur ML Kit dédié dans la configuration actuelle. La reconnaissance de caractères ne vaut pas traduction ni localisation de toute l'interface.
- **GARDE-FOU** : les tests d'OCR vérifient des alias de ressources en russe, chinois, japonais et coréen ; cela ne prouve pas que toutes les catégories et tous les écrans soient couverts.
- **À FAIRE** : traiter IT/JA/KO comme un chantier de localisation complet (chaînes UI, notifications, paramètres, écrans et tests), sans ajouter un choix de langue partiellement traduit. ES reste exclu selon la décision antérieure.

## Lot 157 — robot : classification d'écran versus extraction locale des statistiques

- **FAIT / CONFIRMÉ** : `ScreenRecognitionEngine` sait reconnaître la catégorie d'écran `robots`, mais `LocalOcrExtraction` ne possède que puissance, ressources, héros et éléments incertains. `parseLocalOcrText` n'émet pas de `RobotRecord`.
- **CONSÉQUENCE** : hors ligne ou sans backend, l'écran Robot peut être identifié sans que les champs nom/niveau/puissance/rareté/bonus/compétences soient extraits localement.
- **À FAIRE / BLOQUÉ PAR LES DONNÉES** : constituer un corpus anonymisé de captures annotées (variantes de langues, portraits, colonnes, niveaux, rareté, compétences) avant d'implémenter un parseur local. Ne pas transformer une détection de catégorie en statistiques supposées.

## Lot 158 — prétraitement OCR et plafonds mémoire

- **FAIT / CONFIRMÉ** : le scan facultatif du badge de puissance est limité à 300 000 pixels avec contrôle du débordement ; le crop est localisé et ses bitmaps temporaires sont recyclés.
- **FAIT / CONFIRMÉ** : le second passage de contraste/grayscale est borné à 2 400 pixels sur le plus grand côté ; les captures plus grandes gardent le passage principal sans créer une seconde image complète.
- **GARDE-FOU** : le passage principal conserve l'image d'origine ; les coordonnées du crop sont remappées à la source. Les tests Robolectric couvrent le dépassement de taille et le badge à dégradé pâle.
- **À FAIRE** : tests instrumentés sur captures QHD/4K et appareils à faible mémoire ; mesurer le pic natif Bitmap, pas seulement la taille des buffers Kotlin.

## Lot 159 — nettoyage des fichiers temporaires de capture

- **FAIT / CONFIRMÉ** : le nettoyage vise uniquement les fichiers réguliers nommés `capture_*.tmp`, âgés de plus de 24 h, situés directement dans le répertoire attendu. Les JPEG finalisés sont volontairement exclus car l'inbox peut encore les référencer.
- **GARDE-FOU** : les chemins canoniques sont vérifiés ; les erreurs ordinaires de nettoyage n'interrompent pas la récupération ; les erreurs fatales sont relancées.
- **À FAIRE** : garder les tests de fichiers récents/anciens, sous-répertoires, chemins invalides et échec de suppression dans K ; ne jamais élargir le nettoyage aux JPEG finaux sans consultation de toutes les références inbox/profils.

## Bilan opérationnel

- **FAIT / CODE MODIFIÉ** : lot 155, erreurs fatales Tesseract non masquées ; test unitaire ajouté.
- **FAIT / AUDITÉ** : lots 156–159 ; six langues d'interface, OCR spécialisé JA/KO non sélectionnable, parseur robot local absent, prétraitement borné et nettoyage conservateur des temporaires.
- **À FAIRE** : localisation IT/JA/KO ; corpus robot annoté ; tests appareil QHD/4K et faible mémoire.
- **NON EXÉCUTÉS** : tests, compilation, workflow Actions et APK.
- Aucun profil, capture, compte, secret, token, routine ou donnée Supabase modifié/supprimé.
