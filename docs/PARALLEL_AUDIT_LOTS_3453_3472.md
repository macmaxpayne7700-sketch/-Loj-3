# Audit parallèle — lots 3453–3472

## Périmètre
Durcissement ciblé du nettoyage des fichiers temporaires de capture. Branche de travail : `android/rebuild-from-main`.

## Défaut confirmé
`CaptureTempFileCleanup.deleteAbandoned()` calculait son seuil avec `nowMillis - maxAgeMillis`. Les deux paramètres sont des `Long` et la fonction accepte une horloge injectée. Une valeur d'horloge extrême pouvait donc provoquer un débordement arithmétique et transformer le seuil de nettoyage en valeur positive incohérente, rendant éligibles des fichiers qui ne sont pas réellement anciens.

## Correction
- Le calcul du seuil est maintenant saturé à `Long.MIN_VALUE` lorsqu'une soustraction ferait un underflow.
- La comparaison du timestamp est explicite : horodatage strictement positif et strictement inférieur au seuil saturé.
- Le comportement nominal, l'âge maximal, les filtres de nom/extension, la protection du répertoire canonique et l'exclusion des images finalisées restent inchangés.
- Aucun fichier n'est supprimé en cas de seuil saturé.

## Non-régression ajoutée
`clockUnderflowDoesNotTurnIntoAnAggressiveCleanupCutoff` injecte une horloge proche de `Long.MIN_VALUE`, avec un âge maximal qui ferait déborder la soustraction. Le test vérifie que le fichier temporaire reste présent et que le compteur de suppressions vaut zéro.

## Commits
- Correctif initial : `ba06fcbc3c873036c4b664752dc36b0ab26dce62`
- Test : `ced264d4cbb94684640db8e23347df6faab248ab`
- Ajustement explicite de la comparaison : `65e737a27356e595c55303c209d944b816a5edc9`

## Validation différée
Test ajouté mais non exécuté, conformément à la consigne de ne pas lancer de tests/builds avant la fin des lots. Aucun build, lint, compilation, APK ou workflow Actions lancé. Aucune donnée utilisateur, capture réelle, profil, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé. `main` reste intacte.

## À reprendre
La campagne finale devra vérifier les nettoyages sur appareil, les erreurs d'accès disque, les horodatages inconnus, les changements d'horloge et l'absence de suppression des captures finalisées.
