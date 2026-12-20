# Groupe 2853–2872 — fiabilité des données de progression du Coach

Branche : `android/rebuild-from-main`

## Problème corrigé

`canonicalProgressionBuildingId` supprimait tous les caractères d'un identifiant personnalisé composé uniquement de ponctuation. Lors de l'import ou de la fusion d'observations de bâtiments, `mergeProgressionLevelObservations` reconstruisait ensuite un `ProgressionLevelRecord` avec un identifiant vide, alors que le modèle interdit ces identifiants. Le traitement pouvait donc échouer sur une observation OCR mal formée mais non vide.

## Correction

Le repli de normalisation conserve désormais le libellé d'origine, nettoyé des espaces périphériques et passé en minuscules, lorsque la normalisation alphanumérique produit une chaîne vide. Une entrée réellement vide ou composée d'espaces reste vide ; la validation existante continue donc de la rejeter.

## Test de non-régression

Ajout dans `ProgressionPlayerProfileTest.kt` :
- vérifie que `!!!` reste un identifiant non vide ;
- vérifie que la fusion conserve le niveau et l'horodatage ;
- vérifie qu'une observation OCR n'est pas promue au statut confirmé ;
- vérifie qu'un identifiant réellement vide reste vide.

Test écrit, non exécuté conformément à la consigne de différer la validation globale.

## Périmètre et validation

- Aucun profil joueur, capture, compte, session ou donnée Supabase modifié.
- Aucun build, compilation, test, lint, workflow GitHub Actions ou APK lancé.
- Le lot 2833–2852 précédent reste documenté dans `COACH_LOCALIZATION_AUDIT.md` ; ce groupe ajoute le contrôle analogue pour les identifiants de bâtiments.
- `main` doit rester inchangée ; contrôle de référence effectué avant le groupe.
