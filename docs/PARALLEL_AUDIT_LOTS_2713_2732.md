# Groupe 2713–2732 — lecture bornée de la file cloud locale

## Problème corrigé
`CloudProfilePendingSnapshotStore.read()` utilisait `readBytes()` sur le fichier d'enveloppe JSON. Un fichier local anormalement volumineux pouvait donc provoquer une allocation mémoire proportionnelle à sa taille avant même la validation du payload, alors que celui-ci est plafonné à 750 000 octets.

## Modifications
- Lecture progressive du fichier avec un plafond strict de 4 504 096 octets.
- Limite calculée pour couvrir l'expansion maximale liée à l'échappement JSON du payload (six fois la taille, plus une marge pour l'enveloppe).
- Rejet immédiat si le flux dépasse la limite ; le fichier n'est pas supprimé ni remplacé, afin de préserver les éléments pour diagnostic.
- Test Robolectric ajoutant un fichier de 4 600 000 octets et vérifiant le rejet ainsi que sa conservation.
- Audit cloud mis à jour dans `docs/CLOUD_BACKUP_AUDIT.md`.

## Fichiers
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfilePendingSnapshotStore.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfilePendingSnapshotStoreTest.kt`
- `docs/CLOUD_BACKUP_AUDIT.md`

## Vérification et périmètre
Test ajouté, non exécuté. Aucun build, compilation, lint, GitHub Actions ou APK lancé. Aucun profil, compte, session ou contenu Supabase modifié. Les lots 2713–2732 sont le groupe de suivi, pas 20 fonctionnalités indépendantes.
