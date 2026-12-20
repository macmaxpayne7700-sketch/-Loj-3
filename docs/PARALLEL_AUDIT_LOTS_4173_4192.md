# Groupe 4173–4192 — audit intégration OCR et fusion des observations

## Périmètre

- `ScreenshotAnalysisSupplement.kt` : fusion des observations locales OCR avec l'analyse backend.
- `ScreenshotAnalysisSupplementTest.kt` : tests de priorité serveur, déduplication et incertitude.
- `CaptureAnalysisQueueStoreTest.kt` : persistance, reprise et quarantaine de la file de captures.
- `LandsOfJailOcrParser.kt` et `RussianTesseractOcr.kt` : extraction multilingue et cycle de vie des moteurs OCR.

## Défaut confirmé et corrigé

### Les noms de ressources CJK étaient supprimés pendant la fusion

Le parseur OCR prend en charge les libellés chinois (par exemple 食物, 木材, 钢材, 汽油 et 钻石). En revanche, la fonction `resourceKey` du complément local normalisait les noms avec `[^a-z0-9]`, supprimant tous les caractères chinois.

Conséquence : une ressource reconnue uniquement par OCR local avec un nom chinois obtenait une clé vide et était ignorée par la fusion. Une ressource chinoise équivalente à une ressource serveur pouvait également ne pas être dédupliquée avec sa forme anglaise/française.

Correctif dans `ScreenshotAnalysisSupplement.kt` :
- normalisation Unicode avec `[^\\p{L}\\p{N}]`, conservant les lettres et chiffres de toutes les écritures;
- ajout des alias chinois simplifiés et traditionnels des ressources alimentaires, bois, acier, carburant et gemmes;
- conservation de la règle existante : les valeurs serveur ont priorité lorsqu'une même ressource est déjà présente; les observations locales distinctes restent disponibles.

Test ajouté :
`chineseResourceNamesArePreservedAndCanonicalizedDuringMerge`

Il vérifie que les libellés CJK sont conservés et que 木材 est correctement dédupliqué avec la ressource serveur `Wood`.

## Autres contrôles réalisés

- La fusion des héros et robots utilise des clés normalisées/canoniques et ne remplace pas les valeurs backend déjà présentes.
- Les observations locales restent incertaines; les niveaux non lus ne sont pas inventés.
- Les champs d'incertitude sont dédupliqués.
- La file de captures valide les fichiers privés, met en quarantaine les entrées mal formées ou corrompues et restaure les analyses interrompues à l'état `waiting`.
- Les flux ML Kit/Tesseract ferment les ressources du moteur, préservent l'annulation des coroutines et ne masquent pas les erreurs fatales.
- Aucun autre défaut suffisamment démontré dans le périmètre inspecté.

## Commits

- Correctif de fusion Unicode : `0255dd080cf2a576a653553d325ad62212110622`
- Test de régression : `c82c980c42cf0fae1d83ee7496b02081f07d8163`

## Vérifications différées

Les fichiers modifiés ont été relus après publication. Le test est écrit mais non exécuté. Aucun test, lint, compilation, build, APK ou workflow GitHub Actions n'a été lancé; la campagne complète reste différée jusqu'à la fin des audits.
