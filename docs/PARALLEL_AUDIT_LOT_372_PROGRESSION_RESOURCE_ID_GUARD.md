# Lot 372 — Garde-fou des identifiants de ressources du Coach

## Défaut confirmé

Le profil du Coach ignorait déjà les observations historiques dont la clé de ressource était vide lors de la projection vers les calculateurs. En revanche, ses méthodes publiques `recordManualResourceValue` et `recordResourceCapture` pouvaient encore fabriquer une nouvelle observation avec la clé `progression:stock:` si un appelant leur transmettait un identifiant vide ou composé d'espaces.

Ce défaut créait des données invalides au lieu de refuser la saisie à la frontière du modèle.

## Correction

Dans `ProgressionPlayerProfile.kt` :
- `confirmedStock("")` et `confirmedStock("   ")` renvoient maintenant `null` ;
- l'entrée manuelle et l'enregistrement OCR refusent un identifiant canonique vide ;
- la méthode générique `recordCalculatorObservation` bloque aussi les clés `progression:stock:` dont le suffixe ne désigne aucune ressource ;
- aucune observation `progression:stock:` vide n'est créée par ces deux API.

Les identifiants valides et les alias multilingues continuent de passer par `canonicalProgressionResourceId`.

## Régression ajoutée

Dans `ProgressionPlayerProfileTest.kt`, un test vérifie les lectures vides, les écritures manuelles et OCR vides ou composées d'espaces, les tentatives de contournement par l'API générique, et l'absence de stock projeté après ces refus.

## Statut de validation

Code et test ajoutés sur `android/rebuild-from-main`. Le test n'a pas été exécuté. Aucun Gradle, lint, build Android, GitHub Actions, APK ou modification Supabase n'a été lancé.

Le test d'exécution reste réservé au lot K.
