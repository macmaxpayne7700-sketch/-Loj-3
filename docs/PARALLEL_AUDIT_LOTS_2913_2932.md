# Groupe 2913–2932 — décodage strict des enveloppes cloud

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Périmètre du groupe : intégrité des fichiers locaux de l'outbox de synchronisation cloud.

## Défaut constaté

La lecture bornée de l'enveloppe utilisait la conversion UTF-8 permissive de la JVM. Des octets mal formés étaient remplacés silencieusement par U+FFFD. Une enveloppe locale altérée pouvait ainsi être interprétée différemment des octets réellement stockés, au lieu d'être rejetée comme corrompue.

## Modifications enregistrées

- `CloudProfilePendingSnapshotStore.kt` : décodage par `CharsetDecoder` avec `CodingErrorAction.REPORT` pour les entrées mal formées et non représentables.
- Le plafond de lecture en flux reste en place ; aucun changement de taille maximale ni d'allocation de lecture.
- Le chemin existant de gestion d'erreur refuse l'enveloppe et conserve le fichier pour diagnostic. Aucun snapshot corrompu ne devient éligible à la restauration.
- `CloudProfilePendingSnapshotStoreTest.kt` : test qui injecte une séquence UTF-8 tronquée dans une chaîne du payload imbriqué, puis vérifie que la lecture échoue et que le fichier est conservé.
- `docs/CLOUD_BACKUP_AUDIT.md` : ajout de l'observation, du correctif et des limites de validation.

## Commits

- Correctif : `c55186db7e787aadbbe1e030c89799e6080d0edf`
- Test initial : `6b8243f7610bfa347ce38e1e8f77710e55aba609`
- Ajustement du marqueur de test : `c8c07db5cf4c06104f0cf0b7b764fc3106d1c4fc`
- Documentation : `b160ce327a377135dbba78c9a09cc2aac129213e`

## Validation et limites

- Test de régression ajouté mais **non exécuté**.
- Aucun test global, compilation, build, lint, GitHub Actions ou APK lancé.
- Aucun changement au protocole réseau, au Worker, à la génération ou à l'accusé de réception.
- Aucune donnée de profil, compte, session ou donnée Supabase modifiée.
- Travail limité à `android/rebuild-from-main` ; `main` doit rester inchangée.

Les numéros 2913–2932 identifient le groupe de suivi de 20 lots ; ils ne signifient pas que 20 fonctionnalités autonomes ont été implémentées.
