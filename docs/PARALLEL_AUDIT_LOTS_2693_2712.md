# Groupe 2693–2712 — Ambiguïté des cibles du Coach IA

## Défaut corrigé
Le garde-fou des recommandations utilisait `associateBy` après normalisation des noms de héros. Deux lignes du profil pouvant devenir identiques après suppression des accents ou de la ponctuation, la dernière entrée remplaçait silencieusement l'autre et une cible pouvait être considérée comme vérifiée à tort.

## Changements
- Regroupement des héros par identité normalisée.
- Une cible n'est acceptée que si elle correspond à exactement une entrée du profil.
- Les correspondances multiples sont exclues et signalées comme incertaines, sans choisir arbitrairement une ligne.
- Avertissement traduit dans les sept langues de l'application.
- Test de non-régression avec `Émilie` et `Emilie` dans le même profil.

## Vérification
Test ajouté, non exécuté. Aucun build, lint, workflow Actions ou APK lancé. Aucun profil ou contenu utilisateur modifié.

## Fichiers
- `android/app/src/main/java/com/landsofjail/assistant/model/GameModels.kt`
- `android/app/src/test/java/com/landsofjail/assistant/model/TacticalAdviceRosterGuardTest.kt`

Les lots 2693–2712 constituent le groupe de suivi, pas 20 fonctionnalités indépendantes.
