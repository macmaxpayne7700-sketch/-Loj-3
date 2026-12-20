# Audit parallèle — lots 3473–3492

## Périmètre
Sécurisation de la suppression de la source temporaire MediaProjection, après copie durable dans la file d'analyse. Branche : `android/rebuild-from-main`.

## Défaut confirmé
`ScreenCaptureConsentActivity.deleteStagedCaptureSource()` vérifiait le schéma `file` et le chemin canonique dans le dossier privé `files/captures`, mais ignorait l'autorité, la requête et le fragment de l'URI. Une URI ambiguë telle que `file://remote-host/<chemin-local-capture>` pouvait donc être interprétée à partir de son chemin local et conduire à supprimer une source locale pourtant présentée avec une autorité distante.

## Correction
La suppression n'accepte désormais que les URI de fichier locales non opaques, sans autorité, sans query ni fragment, et dont le chemin est absolu. La vérification du chemin canonique et du parent exact `files/captures` reste obligatoire. Les autres URI sont refusées sans toucher au fichier.

## Test ajouté
`refusesFileUrisWithRemoteAuthorityQueryOrFragment` couvre une autorité distante, une query et un fragment, puis vérifie que le fichier source existe toujours. Les tests existants continuent de couvrir la suppression d'un fichier appartenant au dossier et le refus des chemins extérieurs.

## Commits
- Correctif : `d28be754390186c007b40d4e055273f6e08c4e4f`
- Test : `d863a02572eb4dfc1bdc1c651683ed8dcb8044f6`
- Validation finale de l'autorité : `87692b7d1f90533c76956e3ff4e5b159b89d86fd`

## Validation différée
Test ajouté mais non exécuté. Aucun build, lint, compilation, APK ou workflow Actions lancé. Aucune capture réelle, donnée utilisateur, profil, compte, session, jeton ou donnée Supabase modifié ou supprimé. `main` reste intacte.

## À reprendre
La validation finale devra couvrir les variantes d'URI Android sur appareils réels, les liens symboliques, les courses entre staging et suppression, et les échecs de suppression disque.
