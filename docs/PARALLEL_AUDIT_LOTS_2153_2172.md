# Groupe 2153–2172 — sérialisation des instances de l'outbox

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Réalisé
- Remplacement de la protection limitée à l'instance par un verrou partagé entre toutes les instances `CloudProfilePendingSnapshotStore` du même processus, indexé par répertoire + compte + profil.
- Les opérations de lecture, écriture, allocation de génération et acquittement prennent ce verrou. Le moniteur JVM étant réentrant, les appels imbriqués (ex. `writeNext` → `read`/`write`) restent possibles.
- Ajout d'un test concurrent utilisant deux instances et deux threads ; il vérifie que les générations allouées sont distinctes et successives.

## Limites / sécurité
- Le verrou est inter-instance dans un même processus, pas inter-processus. Aucun verrou OS (`FileLock`) n'est prétendu ni ajouté.
- L'outbox n'est toujours pas raccordée à Compose et le Worker ne la consomme pas. Le réseau conserve son fonctionnement actuel.
- Tests ajoutés mais non exécutés ; pas de build, lint, GitHub Actions ou APK.
- Aucun profil, compte, session ou donnée Supabase modifié ; `main` inchangée.

## Lots
- 2153–2156 : registre de verrous partagé par instance.
- 2157–2160 : sérialisation lecture/écriture/allocation.
- 2161–2164 : sérialisation acquittement/nettoyage.
- 2165–2168 : test concurrent multi-instance.
- 2169–2172 : audit de portée du verrou et critères avant raccordement.
