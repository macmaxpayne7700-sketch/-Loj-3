# Groupe 4133–4152 — audit captures, inbox, quarantaine et nettoyage des images

## Périmètre

- `CaptureInboxValueParser.kt` et `CaptureInboxQuarantine.kt`
- `CaptureTempFileCleanup.kt`
- `OrphanedAnalysisCaptureCleanup.kt` et `OrphanedCaptureSourceCleanup.kt`
- `ScreenshotBitmapDecoder.kt`
- `ScreenshotAnalysisSupplement.kt`
- Tests des files d'attente, quarantaines, nettoyages, décodage et compléments OCR locaux.

## Résultats

### Inbox de captures MediaProjection

- Le parseur accepte uniquement les URI fichier absolues, hiérarchiques et sans autorité, query ou fragment; les entrées JSON invalides sont signalées sans perdre les lignes valides.
- La taille de l'inbox est plafonnée en octets UTF-8 avant parsing; le comptage ne crée pas de copie encodée de la chaîne.
- Les URI avec caractères de contrôle, chemins relatifs ou schémas non-file sont rejetées.
- La quarantaine refuse les types SharedPreferences non pris en charge au lieu de les convertir par `toString()`.
- La quarantaine borne le nombre d'entrées et les octets du journal, prend en compte l'expansion JSON et effectue la conservation et le retrait/remplacement de la source dans le même commit.
- Si le journal existant est invalide, trop volumineux ou saturé, la source reste présente.
- Les appels concurrents de quarantaine sont sérialisés et le test existant vérifie l'absence de perte d'entrées.

Aucun défaut nouveau n'a été démontré.

### Nettoyage des fichiers temporaires et captures finalisées

- Le nettoyage temporaire ne cible que les fichiers `capture_*.tmp` et contrôle le répertoire canonique.
- Les JPEG finalisés ne sont pas inclus dans le nettoyage temporaire.
- Le nettoyage des captures finalisées n'accepte que les noms générés, vérifie les références de toutes les inboxes et s'abstient si une inbox est corrompue, mise en quarantaine, absente ou référence un fichier hors du répertoire attendu.
- Le nettoyage des captures d'analyse vérifie à la fois les références des profils et les files d'attente; une seule référence ambiguë bloque le passage complet.
- Les deux nettoyeurs limitent la suppression aux fichiers générés, non référencés, situés directement dans le répertoire privé et plus anciens que la fenêtre de rétention.
- Les calculs de seuil protègent contre les débordements d'horloge.

Aucun défaut nouveau n'a été démontré dans les chemins examinés.

### Décodage des captures

- Le décodeur effectue d'abord une lecture des dimensions, calcule un échantillonnage puissance de deux et plafonne les dimensions et le nombre de pixels avant l'allocation du bitmap.
- Les calculs intermédiaires utilisent des valeurs larges et un plafond de division évite le sous-dimensionnement dû aux arrondis de BitmapFactory.

Aucun défaut nouveau n'a été démontré.

### Complément OCR local

- Les valeurs backend restent prioritaires; les observations locales ne complètent que les champs absents.
- Les ressources, héros et robots sont dédupliqués par identités normalisées.
- Les champs incertains restent marqués comme tels et le résumé combiné est plafonné.

Aucun défaut nouveau n'a été démontré.

## Décision

Aucun changement de code ni test supplémentaire n'a été ajouté dans ce groupe. Les protections existantes couvrent déjà les scénarios audités; aucun correctif supplémentaire n'est justifié par les éléments examinés.

## Vérifications différées

Inspection statique des sources et tests via GitHub. Aucun test, lint, compilation, build, APK ou workflow GitHub Actions n'a été lancé. La campagne globale reste différée jusqu'à la fin des audits.
