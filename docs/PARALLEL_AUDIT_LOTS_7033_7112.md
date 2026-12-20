# Lots 7033–7112 — chaîne OCR Android, décodage image et gestion des ressources

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`  
Type : audit statique du pipeline OCR et de ses utilitaires de capture.

## Périmètre inspecté

- `android/app/src/main/java/com/landsofjail/assistant/ui/ScreenshotBitmapDecoder.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ocr/OcrImagePreprocessor.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ocr/LandsOfJailOcrParser.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ocr/RussianTesseractOcr.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ocr/ScreenRecognitionEngine.kt`
- `android/app/src/main/java/com/landsofjail/assistant/capture/CaptureInboxValueParser.kt`
- `android/app/src/main/java/com/landsofjail/assistant/capture/CaptureInboxQuarantine.kt`
- `android/app/src/main/java/com/landsofjail/assistant/capture/CaptureTempFileCleanup.kt`

## Résultat de l'audit

Aucun défaut bloquant nouveau n'a été démontré dans les chemins inspectés. Plusieurs protections importantes sont déjà en place et ont été vérifiées dans le code.

### 1. Décodage des captures

- Une première lecture en mode `inJustDecodeBounds` précède l'allocation du bitmap.
- Le calcul de `inSampleSize` utilise des dimensions arrondies vers le haut et borne à la fois le nombre de pixels (12 millions) et chaque dimension (4096).
- Le flux de chaque lecture est fermé avec `use`.
- Les dimensions invalides et les URI qui ne fournissent pas de flux sont rejetées.

### 2. Prétraitement OCR

- L'agrandissement auxiliaire est borné à 2400 pixels sur le plus grand côté.
- La deuxième passe est évitée pour les captures dont le plus grand côté dépasse 2400 pixels.
- La détection du badge de puissance limite le scan à 300 000 pixels et utilise `Math.multiplyExact` pour éviter un débordement de calcul.
- Les bitmaps intermédiaires sont recyclés dans des blocs `finally`, y compris si la copie des pixels échoue.
- Les boîtes OCR du crop sont remappées vers les coordonnées de l'image source avec contrôle du facteur d'échelle.

### 3. Cycle de vie ML Kit et Tesseract

- ML Kit ferme le recognizer sur succès, échec et annulation via une protection atomique contre les doubles fermetures.
- Les exceptions d'annulation sont propagées et les erreurs fatales JVM ne sont pas transformées en simples résultats OCR vides.
- Tesseract sérialise l'accès à son moteur natif, supprime l'itérateur dans `finally` et appelle `engine.clear()` après chaque capture.
- Le modèle russe est copié depuis les assets vers le stockage privé de l'application, sans permission externe ni téléchargement réseau.

### 4. Classification d'écran et boîte de réception de captures

- Le classificateur traite les égalités entre catégories comme ambiguës au lieu de choisir arbitrairement l'ordre du dictionnaire ; son score est explicitement documenté comme heuristique et nécessite une confirmation visuelle.
- La boîte de réception valide les URI `file:`, limite le JSON à 1 Mio et conserve les entrées valides même si d'autres sont corrompues.
- La quarantaine borne le journal à 256 Kio et 512 entrées ; si elle ne peut pas préserver la valeur, elle ne supprime pas la source.
- Le nettoyage ne vise que les fichiers temporaires `capture_*.tmp` anciens, vérifie le répertoire canonique et laisse les JPEG finalisés intacts.

## Points de vigilance à conserver

- Le décodeur ouvre deux fois l'URI (mesure des dimensions, puis décodage). Les fournisseurs de contenu devraient être couverts par des tests où le contenu change ou devient indisponible entre les deux ouvertures ; aucun contournement de la limite mémoire n'a toutefois été prouvé dans le code examiné.
- Une erreur d'initialisation du modèle Tesseract marque le moteur indisponible pour le reste du processus. Cela évite des tentatives coûteuses répétées, mais une erreur transitoire de stockage ne sera pas retentée avant redémarrage du processus. À décider selon le comportement produit souhaité.
- Le pipeline OCR effectue plusieurs passes séquentielles et l'accès Tesseract est volontairement sérialisé ; mesurer les temps sur appareils modestes lors de la campagne finale, sans relâcher les plafonds mémoire.

## Décision de ce lot

Aucun patch appliqué : aucun défaut reproductible n'a été établi par lecture statique et les protections existantes sont cohérentes. Les points de vigilance sont à convertir en tests ciblés lors de la phase de validation finale.

## Validation

- Audit statique uniquement ; aucune capture utilisateur ni données personnelles consultées.
- Aucun test, lint, build, compilation, APK ou workflow GitHub Actions exécuté, conformément à la consigne d'attendre la fin de tous les lots.
- Aucun changement Supabase ou production.
- Aucun changement dans le dépôt GitHub 1.
