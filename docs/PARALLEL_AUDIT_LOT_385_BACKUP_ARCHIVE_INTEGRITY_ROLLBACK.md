# Lot 385 — contrôle croisé de l'intégrité et du retour arrière des archives

Date : 2026-12-14  
Branche : `android/rebuild-from-main`  
Base : `a18b60c05d1ed21295cade5f0ed9036b442586c6`

## Vérifications du code

- L'export lit une seule photographie cohérente des préférences, sous `BackupStorageCoordinator`, et sérialise les profils avant la création du manifeste.
- Les images sont transférées vers des fichiers temporaires privés avec limite de taille, calcul SHA-256 incrémental et synchronisation du fichier avant publication.
- L'import vérifie le format/version, la liste exacte des entrées, les empreintes du manifeste, le nombre d'images et les références d'images avant de publier les profils.
- Les images déjà présentes ne sont réutilisées que si leur taille et leur SHA-256 sont valides.
- Les nouvelles images sont publiées avant les références SharedPreferences ; si l'écriture des préférences échoue, les fichiers créés sont supprimés, sauf si le retour arrière lui-même échoue. Dans ce dernier cas, ils sont conservés pour permettre la récupération.
- Les préférences sont remplacées avec un `commit()` synchrone. Les autosauvegardes en attente sont invalidées avant et après l'import, sous le verrou commun.
- Les entrées temporaires d'images ZIP sont nettoyées dans un `finally`, y compris si la validation échoue.
- L'import complet remplace également les préférences SvS et les données Coach propres aux profils ; les tests présents vérifient notamment la suppression des données « tablette uniquement » qui ne figurent pas dans l'archive source.

## Tests déjà écrits, non exécutés

Le fichier `PlayerProfileBackupArchiveTest.kt` couvre notamment :
- restauration Coach multi-profils et suppression des profils Coach propres à la tablette ;
- effacement des objectifs/SvS de destination quand la sauvegarde source ne contient aucune valeur ;
- erreurs tardives d'images et nettoyage des fichiers temporaires ;
- conservation d'images vérifiées déjà présentes ;
- échec d'import sans remplacement des données de profils existantes ;
- restauration des marqueurs SharedPreferences pendant un retour arrière.

## Conclusion

Aucun défaut certain nouveau identifié dans cette relecture statique ; pas de correction de code spéculative. La logique est protégée par des tests ciblés, mais ces tests ne sont pas une preuve d'exécution.

## Validations encore indispensables

- Exécuter les tests ciblés puis la suite finale (lot K), sans consommer la quota Actions prématurément.
- Faire un vrai transfert sur deux appareils : export sur téléphone, copie du ZIP, import sur tablette, comparaison des profils, Coach, Alliance, routines, ressources, captures et historiques.
- Contrôler le cas d'une coupure pendant l'écriture et vérifier que le téléphone source reste inchangé.
- Confirmer sur appareil la reprise d'un upload TUS interrompu et la restauration cloud après téléchargement.

Aucun test/build/Actions/APK exécuté ou lancé. Aucun changement Supabase. Aucune donnée locale utilisateur modifiée.
