# Audit parallèle — lots 4213–4232

## Périmètre
Cohérence des observations OCR/localisées entre le parseur, les profils de progression et les calculs du Coach IA.

## Défaut confirmé
Le groupe précédent a ajouté des libellés OCR chinois simplifiés et traditionnels pour les six ressources. Le parseur conserve ces ressources sous des catégories canoniques, mais la fonction `canonicalProgressionResourceId` ne couvrait pas tous les alias chinois récemment ajoutés. En particulier, `粮食`, `黄金`/`黃金` et `鑽石` pouvaient rester sous des identifiants distincts lors de la résolution d'observations importées ou localisées. Cela pouvait empêcher la fusion avec le stock canonique food/gold/diamonds.

## Correction
Ajout des alias manquants dans `ProgressionPlayerProfile.kt` :
- nourriture : 粮食 ;
- or : 黄金, 黃金 ;
- diamants : 鑽石.

Les alias déjà présents pour nourriture, bois, acier, essence et diamants simplifiés sont conservés. Les règles de résolution des conflits, les priorités de confirmation manuelle et les timestamps ne changent pas.

## Test ajouté
`canonicalizesSimplifiedAndTraditionalChineseResourceAliases` vérifie les dix variantes chinoises simplifiées/traditionnelles sur les six catégories.

## Audit complémentaire
Les calculs du Coach excluent les coûts nécessitant confirmation, ne soustraient que les stocks confirmés, et marquent les étapes bloquées ou inconnues sans inventer de durée. Le profil de progression normalise les observations de stock et de niveau avant résolution, conserve les conflits et refuse les identifiants vides. Aucun autre défaut suffisamment démontré n'a été modifié dans ce groupe.

## Vérifications et limites
- Sources et tests existants consultés avant modification.
- Fichiers modifiés publiés sur `android/rebuild-from-main`.
- Tests écrits mais non exécutés, conformément à la consigne de différer la campagne globale.
- Aucun lint, build, compilation, APK ou workflow Actions lancé.

## Commits
- Modèle : `431b688b171a1e2de52a358ae0b12a703a9678d4`
- Test : `4f399589b70542c0c32fe52f5c479baae328e645`
