# Lot 389 — autosave et captures pendant une restauration ZIP

Date : 14 décembre 2026  
Branche : `android/rebuild-from-main`  
Base auditée : `fbc280675e5845f5bce569424e8e40eb4d225af8`

## Périmètre

Relecture croisée de :
- `BackupStorageCoordinator.kt`
- `PlayerProfileBackupArchive.kt`
- `LandsOfJailApp.kt`
- chemin de restauration cloud ZIP, rechargement du profil et effet Compose d'autosauvegarde.

Aucun test, lint, build Gradle, workflow Actions, APK ou changement Supabase n'a été lancé.

## Résultats confirmés

1. **Autosauvegardes en attente** — les générations de profils et routines sont allouées sous le verrou exclusif. L'import ZIP invalide les générations avant l'import et de nouveau avant de libérer le verrou. Une sauvegarde ancienne qui reprend ensuite ne peut donc pas valider sa génération.
2. **Capture déjà en attente** — la restauration cloud contrôle les états UI avant de commencer, puis vérifie à nouveau les files persistées dans le callback `beforeImport`, exécuté sous le verrou exclusif immédiatement avant la lecture de l'archive.
3. **Écriture de confirmation OCR** — l'enregistrement du contrôle d'une capture passe lui aussi par `BackupStorageCoordinator.withExclusive` et vérifie sa génération avant de committer le profil. Le bouton de confirmation est désactivé pendant la pause d'autosauvegarde.
4. **État UI après import** — le rechargement du profil restauré a lieu pendant que `isBackupImporting` et `pauseProfileAutosave` restent actifs. Il réhydrate le profil actif, les héros, robots, ressources, bâtiments, progression, alliance et historique Gorille, puis incrémente `backupRestoreGeneration`.
5. **Restauration cloud d'un profil unique** — elle est refusée pendant l'import ZIP et ne construit pas son instantané avant ce contrôle (correction du lot 388).

## Limite à surveiller

Le verrou protège les écritures de profils et la restauration, mais les états transitoires de capture (MediaProjection, partage entrant et file d'analyse) ne sont pas tous mutés sous ce verrou. Le contrôle final relit les files persistées ; il ne relit pas chaque indicateur Compose volatile. L'audit ne démontre pas qu'une capture puisse être perdue : la confirmation OCR reste bloquée pendant l'import et la file de capture est séparée des préférences de profils. En revanche, ce découplage doit être couvert par un scénario appareil avant validation finale.

## Verdict

Aucun nouveau défaut certain de corruption ou d'écrasement de profil n'a été établi dans ce lot. Pas de modification Kotlin justifiée sur la seule base de cette revue statique.

## Validation réservée au lot K

- Démarrer une capture et laisser une analyse en attente : l'import ZIP doit être refusé.
- Démarrer le téléchargement cloud ZIP, puis faire arriver une capture avant l'import : le contrôle final doit refuser l'import si la file persistée est non résolue.
- Tenter de confirmer une analyse pendant l'import : l'action doit rester indisponible.
- Faire terminer l'import, vérifier le profil restauré, puis confirmer une nouvelle capture : aucune donnée antérieure ne doit réapparaître.
- Provoquer une autosauvegarde juste avant l'import et vérifier qu'elle ne réécrit pas le profil restauré après libération du verrou.

## État

Audit statique documenté. Pas de code modifié. Pas de test exécuté. Les données locales du téléphone et Supabase n'ont pas été touchés.
