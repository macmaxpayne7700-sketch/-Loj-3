# Groupe 2873–2892 — robustesse des observations OCR du Coach

Branche : `android/rebuild-from-main`

## Problème corrigé

`mergeProgressionLevelObservations` normalisait chaque identifiant de bâtiment entrant, puis reconstruisait systématiquement un `ProgressionLevelRecord`. Une observation OCR avec un identifiant vide ou composé uniquement d'espaces produisait un identifiant canonique vide ; le constructeur rejetait alors l'enregistrement. Une ligne OCR mal formée pouvait donc interrompre la fusion de toute une capture, même si d'autres observations étaient exploitables.

## Correction

La fusion calcule désormais l'identifiant canonique de chaque observation et ignore uniquement celles dont le résultat est vide. Les observations valides continuent d'être fusionnées. Les enregistrements existants ne sont pas modifiés et aucune observation OCR n'est promue au statut confirmé.

## Test de non-régression

Ajout dans `ProgressionPlayerProfileTest.kt` :
- injecte une observation dont l'identifiant contient uniquement des espaces ;
- vérifie que cette observation est ignorée ;
- vérifie que le niveau confirmé déjà enregistré reste intact ;
- vérifie que l'observation valide `warehouse` est conservée comme non confirmée avec son niveau et son horodatage.

Test écrit, non exécuté conformément à la consigne de différer la validation globale.

## Périmètre et validation

- Aucun profil joueur, capture, compte, session ou donnée Supabase modifié.
- Aucun build, compilation, test, lint, workflow GitHub Actions ou APK lancé.
- Audit cumulatif mis à jour dans `COACH_LOCALIZATION_AUDIT.md`.
- `main` inchangée (SHA de référence : `592b02bbe25cf575beaa6bb1983b6cbb95f3465a`).
