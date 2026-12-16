# Groupe 2173–2192 — verrouillage inter-processus de l'outbox

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Réalisé
- Le verrou en mémoire est maintenant un `ReentrantLock` équitable, partagé par chemin de répertoire + compte + profil.
- Les opérations externes acquièrent un verrou OS avec `FileChannel.lock()` sur un fichier `.lock` stable dans `noBackupFilesDir`.
- Les appels imbriqués (allocation → lecture/écriture, acquittement → lecture) réutilisent le verrou OS extérieur grâce au compteur de réentrance ; ils ne réacquièrent pas le même `FileLock`.
- Ajout d'un test de création/stabilité du fichier `.lock` et d'isolation par compte. Le test concurrent à deux instances du groupe précédent reste présent.

## Limites importantes
- Aucun test n'a démarré deux processus Android réels ; la contention inter-processus n'est donc pas validée en exécution.
- Ne pas supprimer un fichier `.lock` tant qu'une opération pourrait être active : une recréation pourrait produire un inode différent et casser la coordination.
- L'outbox n'est toujours pas raccordée à Compose et WorkManager ne la consomme pas. Le réseau garde le chemin actuel.
- Tests écrits mais non exécutés ; pas de build, lint, GitHub Actions ou APK.
- Aucun profil, compte, session ou donnée Supabase modifié ; `main` inchangée.

## Lots
- 2173–2176 : audit du verrouillage et compatibilité Android minSdk 26.
- 2177–2180 : verrou JVM réentrant par compte/profil.
- 2181–2184 : verrou OS `FileChannel.lock()` et réutilisation imbriquée.
- 2185–2188 : test de présence/stabilité et isolation du fichier de verrouillage.
- 2189–2192 : audit de contention réelle, durée de vie du fichier et critères avant raccordement.
