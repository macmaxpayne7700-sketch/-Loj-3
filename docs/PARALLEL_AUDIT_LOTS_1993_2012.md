# Rapport parallèle — lots 1993–2012

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Périmètre : autosave cloud du profil actif et découvrabilité des tests.

## Constat
Le flux foreground Compose classait les conflits comme `CONFLICT`, mais toutes les autres erreurs comme `ERROR`. Cela masquait le caractère temporaire d'une coupure réseau ou d'un timeout, alors que le Worker utilise déjà une politique de classification permettant de distinguer les erreurs réessayables.

## Modifications
1. Le profil actif enregistre maintenant `QUEUED` lorsqu'une erreur est reconnue comme temporaire par `isRetryableCloudSyncFailure()`.
2. Les conflits (anglais/français) restent `CONFLICT` ; les erreurs non temporaires restent `ERROR`.
3. Le résultat booléen de l'écriture du statut est contrôlé. Si elle échoue, le message visible le signale explicitement.
4. Le test de durabilité du Worker ajouté au groupe précédent était placé après l'accolade fermante de la classe JUnit. Il a été replacé dans la classe afin d'être détecté par le runner. Un contrôle source-level supplémentaire vérifie la classification du profil actif.

## Limite importante
Le profil actif reste géré par Compose et exclu du Worker pour éviter deux écritures concurrentes. `QUEUED` reflète désormais correctement une erreur temporaire, mais ne garantit pas encore à lui seul une reprise persistante après fermeture forcée. Ce point reste ouvert et devra être traité avec une architecture de transfert à écrivain unique.

## Validation
- Tests écrits, non exécutés.
- Aucun build, lint, APK ou workflow Actions lancé.
- Aucune donnée Supabase, session, sauvegarde ou donnée joueur modifiée.
- `main` non modifiée.
