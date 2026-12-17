# Lots 7353–7432 — import PWA des captures et pression mémoire

## Périmètre inspecté
- `src/components/ShareCaptureModal.tsx` : sélection fichier, glisser-déposer, FileReader, décodage image, compression Canvas et file d’analyse séquentielle.
- `src/App.tsx` : file IndexedDB des captures en échec et restauration de cette file.
- `server.ts` : limites du corps HTTP des routes d’analyse.

## Défaut confirmé — absence de plafonds avant lecture et décodage des fichiers
Dans `ShareCaptureModal.tsx`, `enqueueFiles` filtre uniquement sur `file.type.startsWith('image/')`, puis traite chaque fichier sans limite de taille, de nombre ni de volume total. `compressImageForUpload` lit d’abord le fichier entier avec `FileReader.readAsDataURL`, puis le décode en `HTMLImageElement`; la réduction à 1100 px n’intervient qu’après le décodage.

Conséquence : un fichier image gigantesque ou une sélection composée d’un très grand nombre d’images peut provoquer une forte allocation mémoire et bloquer/faire fermer l’onglet sur mobile avant même la compression. Le traitement séquentiel des appels réseau ne protège pas cette phase d’import, car tous les fichiers sélectionnés sont compressés et conservés dans la file avant l’analyse automatique.

La route serveur `/api/analyze-screenshot` est en outre derrière `express.json({ limit: '15mb' })` : le client ne donne pas de retour anticipé sur la taille du payload Base64 et peut préparer un lot que le serveur rejettera ensuite.

## Éléments positifs vérifiés
- Les fichiers non-image sont filtrés.
- Les images sont converties en JPEG et réduites à une dimension maximale de 1100 px après décodage.
- Les analyses réseau de la file sont séquentielles, et les erreurs sont attachées à l’élément concerné.
- La file IndexedDB des captures en échec conserve au plus cinq éléments après insertion.

## Recommandation
Avant toute lecture, imposer des limites explicites : taille maximale par fichier, nombre maximal de fichiers par import, budget total de l’import et nombre maximal d’éléments en attente dans la file. Rejeter chaque fichier hors limites avec un message lisible, sans interrompre le traitement des autres fichiers valides. Ajouter une protection contre les dimensions excessives après décodage, puis vérifier que le payload JPEG encodé reste sous le budget HTTP avec marge. Les valeurs doivent être centralisées et cohérentes avec la limite serveur de 15 MiB.

## Décision de ce lot
Audit et rapport uniquement. Aucun correctif appliqué : les plafonds doivent être définis comme un contrat commun entre import PWA, stockage local et API, plutôt que d’ajouter des seuils isolés qui pourraient surprendre les utilisateurs.

## Validation
- Inspection statique des fichiers listés ci-dessus uniquement.
- Aucun test, lint, build, compilation, APK ou GitHub Actions exécuté, conformément à la consigne de différer la validation globale jusqu’à la fin des lots.
- Aucun changement Supabase ou production.
- Dépôt de travail : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`. Le dépôt GitHub 1 n’a pas été modifié.
