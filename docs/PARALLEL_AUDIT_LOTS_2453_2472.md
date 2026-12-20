# Groupe de lots 2453–2472 — fiabilité des sources du Coach

Branche : `android/rebuild-from-main`

## Objectif

Empêcher qu'une référence de source importée ou issue de données communautaires soit exposée comme lien consultable si son schéma ou son hôte est invalide ou dangereux.

## Modifications

- `ProgressionCoach.kt` : ajout de `isSafeProgressionSourceUrl`.
- Seules les URL absolues HTTP et HTTPS avec un hôte et sans identifiants intégrés sont conservées dans `ResourceRequirement.sources`.
- Les références malformées, `javascript:`, `file:`, les URL sans hôte et celles contenant des identifiants sont écartées.
- Le filtrage des références ne modifie ni les coûts ni leur niveau de confiance : toutes les quantités admissibles continuent d'être comptabilisées.

## Tests ajoutés

Dans `ProgressionCoachTest.kt` :
- URL HTTP(S) valides et schéma en majuscules.
- Rejet des schémas non web, URL malformées, hôte absent et identifiants intégrés.
- Vérification que les sources dangereuses sont retirées sans perdre les coûts correspondants.

Tests ajoutés mais non exécutés conformément à la consigne de différer la validation globale.

## Hors périmètre

Aucun build, test global, lint, workflow Actions ou APK lancé. Aucune donnée utilisateur, aucun profil et aucune donnée Supabase modifiés. La branche `main` n'a pas été modifiée.

## Suite

À vérifier lors de la validation finale : rendu et ouverture des sources dans l'interface Android, puis exécution des tests unitaires.
