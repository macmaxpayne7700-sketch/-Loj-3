# Groupe 5753–5792 — audit de localisation de l’historique des captures

## Périmètre inspecté
- `ui/HistoryScreen.kt`
- `ui/LandsOfJailApp.kt` (raccordement de l’onglet Historique)
- `model/GameModels.kt` (enum des langues prises en charge)
- Tests de dates du journal et nouveaux tests de localisation

## Défaut confirmé
L’écran Historique affichait en français uniquement :
- le message d’état vide ;
- le compteur des champs incertains.

Le reste de l’application expose sept langues (`FR`, `EN`, `DE`, `TR`, `RU`, `ZH`, `IT`). L’écran ignorait la langue active, ce qui créait une rupture visible dès que l’utilisateur quittait le français.

## Correctif appliqué
- `HistoryScreenExtracted` reçoit maintenant `currentLang`.
- Le point de raccordement dans `LandsOfJailApp.kt` transmet la langue active.
- Le message d’historique vide est traduit dans les sept langues.
- Le libellé des champs incertains est traduit dans les sept langues et le nombre est borné à zéro minimum.
- Les données d’analyse, les dates, les images et les résumés des captures ne sont pas modifiés.

Commits code :
- `6de06888010311621ac14e9bc4f51ce0db5268ee` — libellés localisés.
- `36ea324ee7f5476eb1e098b5c06a1aa07afdd81b` — transmission de la langue active.
- `cb1d7706a472036474ef4ef5247f10723364eb22` — tests unitaires ajoutés.

## Contrôle après écriture
Readback GitHub effectué sur les trois fichiers modifiés/créés :
- `HistoryScreen.kt` : paramètre de langue, message vide localisé et branche chinoise présents ;
- `LandsOfJailApp.kt` : appel `HistoryScreenExtracted(analyses, currentLang)` présent ;
- `HistoryScreenLocalizationTest.kt` : tests de présence des traductions, du nombre et des libellés FR/EN présents.

## Limites et statut
- Les tests ajoutés n’ont pas été exécutés.
- Aucun test global, lint, compilation, build, APK ou GitHub Actions lancé, conformément à la consigne d’attendre la fin de tous les lots.
- Aucun changement Supabase, SQL, RLS ou production.
- Dépôt modifié : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main` uniquement.
- Dépôt GitHub 1 `Macfly125/Land-of-jail-assistante-` non modifié.
