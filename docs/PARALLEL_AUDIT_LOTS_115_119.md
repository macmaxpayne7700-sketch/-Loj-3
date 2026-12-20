# Lots 115–119 — migrations historiques, files de captures et récupération des fichiers

Branche : `android/rebuild-from-main`. Audit statique du commit de départ `f7f58378e9a1355f478b180abcc92affce634c63`. Aucun build, test, workflow Actions ou APK exécuté.

## Lot 115 — migration du profil historique à plusieurs champs
- **AUDITÉ / GARDE-FOU PRÉSENT** : `LegacyProfileMigration` conserve les préférences historiques ; les champs indépendants sont fusionnés seulement dans les champs absents du profil actuel.
- **AUDITÉ / GARDE-FOU PRÉSENT** : une valeur SharedPreferences de type inattendu est copiée dans une entrée `legacy_corrupt_*`, puis la migration s'arrête. Un JSON illisible est également préservé avant arrêt.
- **AUDITÉ / GARDE-FOU PRÉSENT** : le marqueur `legacy_profile_migration_blocked_v1` empêche la fusion des anciennes données locales de la tablette après restauration ZIP.
- **À FAIRE** : test de panne du commit de quarantaine, test de redémarrage après quarantaine et matrice de valeurs corrompues pour tous les champs historiques (analyses, héros, ressources, puissance, alliance, gorille).
- **NON MODIFIÉ** : aucune donnée historique ni aucun marqueur de migration.

## Lot 116 — migration de progression du Coach et stocks Forticlad
- **AUDITÉ / GARDE-FOU PRÉSENT** : les migrations DataStore/SharedPreferences/Forticlad gardent les sources ; le marqueur de migration n'est validé qu'après commit du nouvel état.
- **AUDITÉ / GARDE-FOU PRÉSENT** : les marqueurs présents avec un type inattendu interrompent la migration ; les quantités négatives, fractionnaires, chaînes et Float ambigus au-delà de 2^24 sont refusés sans conversion silencieuse.
- **AUDITÉ / GARDE-FOU PRÉSENT** : un checkpoint vide peut être écrit pour empêcher une ancienne progression de destination de réapparaître après export ZIP.
- **À FAIRE** : compléter les tests de panne entre lecture des sources, commit cible et checkpoint ; vérifier la reprise après redémarrage et la coexistence des deux anciennes sources.
- **NON MODIFIÉ** : aucun stock, profil de progression ou DataStore.

## Lot 117 — récupération de la boîte de partage Android
- **AUDITÉ / GARDE-FOU PRÉSENT** : l'inbox de partage est relue au démarrage ; les valeurs mal typées ou JSON invalides sont mises en quarantaine avant retrait ; le verrou de sauvegarde protège cette récupération.
- **RISQUE RÉSIDUEL À TESTER** : dans `MainActivity.handleShareIntent`, le résultat booléen du commit de l'inbox n'est pas contrôlé avant de transmettre le lot en mémoire à l'écran. Le parcours normal peut ensuite copier et enregistrer chaque capture dans la file durable, et l'inbox n'est consommée qu'après cette confirmation. Mais si le commit inbox échoue et que la copie/file durable échoue aussi avant la mort du processus, le partage reçu n'a plus de point de reprise durable.
- **À FAIRE** : test de panne combinée (commit inbox refusé + échec staging/commit file + arrêt processus) et retour utilisateur explicite quand aucune copie durable n'a été validée.
- **NON MODIFIÉ** : aucune inbox, permission URI ou capture.

## Lot 118 — nettoyage des fichiers d'analyse orphelins
- **AUDITÉ / GARDE-FOU PRÉSENT** : seuls les noms UUID attendus dans le répertoire privé `analysis-captures` sont candidats ; les fichiers récents, référencés, externes ou de nom non reconnu sont conservés.
- **AUDITÉ / GARDE-FOU PRÉSENT** : une photographie de profil illisible, une file corrompue, un chemin externe ou un fichier référencé manquant interrompent le nettoyage au lieu d'autoriser une suppression hasardeuse.
- **RISQUE RÉSIDUEL À TESTER** : le nettoyage lit les références des profils et files, puis supprime les fichiers sans prendre lui-même le verrou `BackupStorageCoordinator` ni les mutex de staging/traitement. Le seuil de 24 heures réduit fortement le risque pour les nouveaux fichiers, mais la sérialisation du scan et de la suppression avec les écritures concurrentes n'est pas démontrée.
- **À FAIRE** : test déterministe d'une modification de profil/file pendant le nettoyage ; examiner l'ordre des mutex avant d'ajouter un verrou, afin d'éviter tout deadlock.
- **NON MODIFIÉ** : aucun fichier image supprimé.

## Lot 119 — nettoyage des captures MediaProjection et temporaires
- **AUDITÉ / GARDE-FOU PRÉSENT** : les JPEG finaux ne sont pas traités comme des temporaires ; seuls les fichiers `capture_*.tmp` anciens sont candidats au nettoyage.
- **AUDITÉ / GARDE-FOU PRÉSENT** : les JPEG finalisés sont supprimés uniquement s'ils ont le nom généré attendu, sont dans le répertoire privé, ne figurent pas dans les références de l'inbox et dépassent la rétention de 24 heures.
- **AUDITÉ / GARDE-FOU PRÉSENT** : une inbox de capture corrompue ou un URI incohérent bloque le nettoyage ; les erreurs fatales ne sont pas avalées.
- **À FAIRE** : test d'arrêt brutal entre renommage atomique du JPEG et commit de l'inbox, test de refus de suppression et test de reprise après commit partiel.
- **NON MODIFIÉ** : aucun JPEG final, fichier temporaire ou répertoire.

## Bilan des lots 115–119
- **FAIT / AUDITÉ** : protections de migration historique, checkpoint Coach, quarantaine des données illisibles et limites des nettoyages.
- **RISQUES RÉSIDUELS** : partage entrant sans commit durable, synchronisation des nettoyages avec les écritures concurrentes.
- **À FAIRE** : tests de panne/reprise et concurrence énumérés ci-dessus.
- **NON EXÉCUTÉS** : tous les tests, compilation, lint, build, Actions et APK.
- Aucune donnée utilisateur, capture, archive, session, token, compte ou donnée Supabase modifié/supprimé.
