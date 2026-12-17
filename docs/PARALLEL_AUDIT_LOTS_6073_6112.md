# Audit parallèle 6073–6112 — robustesse du pipeline OCR et reconnaissance visuelle

## Périmètre inspecté

- `OcrImagePreprocessor.kt` et `OcrImagePreprocessorRegressionTest.kt`
- `ScreenRecognitionEngine.kt` et `ScreenRecognitionEngineTest.kt`
- `RussianTesseractOcr.kt`
- `RobotPortraitMatcher.kt`
- `ScreenshotBitmapDecoder.kt` et `ScreenshotBitmapDecoderTest.kt`

## Résultats

### Décodage et mémoire des captures
- Le décodeur effectue d’abord une lecture des dimensions sans allocation bitmap, puis calcule un échantillonnage puissance de deux.
- Le calcul tient compte des dimensions arrondies vers le haut par BitmapFactory et borne le résultat à 12 millions de pixels et 4096 pixels par côté.
- Les panoramas sont également réduits même lorsque leur nombre total de pixels est modéré.
- Les flux d’entrée sont fermés via `use`. Les dimensions nulles/négatives sont rejetées.
- Les tests existants couvrent les limites, l’arrondi, les panoramas et les dimensions invalides.

### Prétraitement OCR
- Le second passage amélioré reste borné à 2400 pixels sur le plus grand côté.
- Le crop facultatif du badge de puissance valide d’abord la géométrie VIP et limite le balayage couleur à 300 000 pixels.
- Les coordonnées des boîtes sont remappées vers l’image d’origine ; les facteurs d’échelle non positifs ou non finis sont rejetés.
- Les bitmaps temporaires du crop et de son agrandissement sont recyclés dans des blocs `finally`, y compris en cas d’échec de copie/allocation.
- Les tests couvrent les géométries invalides, les débordements, le remappage et la préservation du dégradé pâle.

### Classification des écrans
- La normalisation Unicode conserve les lettres de scripts non latins et enlève les marques diacritiques.
- Les correspondances utilisent des mots/expressions entiers pour éviter les faux positifs par sous-chaîne ; les libellés chinois sont traités sans exiger d’espaces.
- Les termes génériques (Robot, Lab, Wave, Fuel, Upgrade, Felon) exigent un contexte, et les égalités entre catégories restent non classées.
- Le score est explicitement heuristique ; même plusieurs indices concordants imposent une confirmation visuelle.
- Les tests couvrent notamment les ambiguïtés Donjon/Arrest, les intitulés de robots/bâtiments et les libellés multilingues.

### OCR russe Tesseract
- Le modèle est copié dans le stockage privé de l’application, via un fichier temporaire puis renommage.
- L’accès à l’instance native est sérialisé ; l’itérateur est supprimé et les buffers de page/image sont libérés après chaque reconnaissance.
- Les erreurs natives ordinaires rendent une liste vide afin de laisser le pipeline principal continuer ; les erreurs fatales JVM sont propagées.
- L’absence ou l’échec du modèle désactive le fallback pour le processus courant sans bloquer ML Kit.

### Identification visuelle des robots
- Les dimensions et le nombre de pixels des templates sont vérifiés en arithmétique Long avant comparaison.
- Les variantes d’un même robot sont regroupées avant le calcul de l’écart avec le second candidat.
- Les identités de catalogue incohérentes, les dimensions incompatibles, les scores trop faibles ou trop proches sont rejetés ; le portrait ne déduit jamais niveau, rareté ou compétences.

## Décision

Aucun défaut suffisamment démontré dans les chemins examinés. Aucun correctif de code n’a été appliqué. Les contrôles existants rendent explicites les limites mémoire, les géométries, les ambiguïtés de classification et les échecs du moteur natif.

## Vérifications différées

Aucun test, lint, compilation, build, APK ou workflow GitHub Actions n’a été lancé. Les fichiers de tests ont été inspectés uniquement. Aucune opération Supabase, SQL, RLS ou production n’a été effectuée.
