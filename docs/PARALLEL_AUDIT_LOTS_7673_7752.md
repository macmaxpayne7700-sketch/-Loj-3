# Groupe 7673–7752 — audit du journal, historique et routines Android

## Périmètre inspecté
- `HistoryScreen.kt` : rendu des analyses, images, dates et champs incertains.
- `ResourcesScreen.kt` : journal personnel d'événements, calculs Forticlad, routines et sauvegarde des minuteries.
- `AdviceScreen.kt` : validation locale des ratios Gorilla et enregistrement des essais.
- Tests existants repérés : `ResourcesRoutineFailureTest.kt`, `RoutineStateRecoveryTest.kt`.

## Résultat
Aucun nouveau défaut bloquant suffisamment démontré pour justifier une modification de code dans ce groupe.

## Protections vérifiées
- Le journal d'événements valide la date avant enregistrement, réutilise l'identifiant d'une entrée pour le même événement et la même date, et trie les entrées par date de mise à jour.
- Les libellés du journal et les formats d'aide sont fournis pour les sept langues Android.
- Le journal Gorilla refuse les dégâts nuls/négatifs et exige des ratios entiers compris entre 0 et 100 dont la somme est exactement 100.
- Les routines restaurent leur état après changement de génération de restauration ; l'autosauvegarde est suspendue pendant la restauration et protégée par le coordinateur exclusif ainsi qu'un numéro de génération.
- Une erreur de chargement des routines empêche l'autosauvegarde d'un état par défaut à la place des données qui n'ont pas pu être lues.
- L'historique affiche un état vide explicite et ne suppose pas qu'une miniature existe pour chaque analyse.

## Points à couvrir dans les tests finaux
- Restaurations ZIP répétées et rapprochées pendant que l'écran Ressources est ouvert.
- Processus Android tué pendant une mise à jour de minuterie.
- Plusieurs entrées d'événement le même jour, import de données anciennes et suppression d'une entrée.
- Images d'historique absentes, URI non décodable et liste longue.

## Publication et validation
- Rapport d'audit uniquement : aucun changement de code dans ce groupe.
- Aucun test automatisé, lint, build, compilation Android, APK ou workflow Actions exécuté.
- Aucun changement Supabase ou production.
- Dépôt : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`.
- GitHub 1 non modifié.
