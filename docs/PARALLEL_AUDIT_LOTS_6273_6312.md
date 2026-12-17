# Groupe 6273–6312 — audit de fusion des analyses PWA

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`

## Périmètre

Audit ciblé de la fusion OCR/vision dans la version web/PWA, en particulier la conservation des corrections manuelles lors d'une nouvelle analyse. Fichiers examinés :
- `src/utils/storage.ts`
- `src/types/game.ts`
- `src/App.tsx`

Aucun test, lint, build, APK ou workflow Actions n'a été exécuté.

## Défauts confirmés

### 1. Une nouvelle analyse peut annuler la validation manuelle d'un héros

Dans `mergeAnalysisIntoState`, lorsqu'un héros déjà connu est fusionné avec une nouvelle observation, l'objet produit définit systématiquement `verifieManuellement: false`. Cette valeur est imposée même si le héros existant avait été vérifié manuellement et que la nouvelle observation OCR est incertaine.

Conséquence : une simple nouvelle capture peut faire perdre l'état de validation manuelle et présenter de nouveau comme non vérifiée une donnée précédemment confirmée. La fusion remplace également plusieurs champs descriptifs avec les valeurs entrantes sans appliquer une règle générale de priorité à la validation manuelle.

### 2. La fusion des ressources ne protège pas les valeurs vérifiées manuellement

La fusion des ressources construit une entrée avec `...incoming` pour une ressource de même nom normalisé, puis met à jour `derniereMaj`. Elle ne conserve pas explicitement les champs manuels de l'entrée existante, notamment `verifieManuellement`, la quantité confirmée et les métadonnées d'incertitude.

Conséquence : une nouvelle lecture OCR peut remplacer une quantité saisie et vérifiée manuellement par une observation automatique, y compris si celle-ci est incertaine. Cela crée une régression de confiance des données dans l'inventaire PWA.

## Recommandation

Définir une politique de fusion commune et explicite :
1. Une valeur existante marquée `verifieManuellement` reste prioritaire sur une observation automatique, sauf action explicite de l'utilisateur pour la remplacer.
2. Une observation OCR incertaine ne doit pas écraser une valeur confirmée.
3. Une nouvelle observation fiable peut être conservée comme proposition/historique sans déclasser silencieusement la valeur manuelle.
4. Ajouter des tests unitaires couvrant héros et ressources : valeur manuelle existante + OCR incertain, OCR fiable, et confirmation explicite de remplacement.

Aucun patch n'a été appliqué dans ce lot : la politique métier de remplacement manuel doit être définie de façon cohérente pour les héros, compétences, robots et ressources avant de modifier la fusion.

## Vérifications et limites

- Le défaut est visible directement dans la fusion PWA de `src/utils/storage.ts`.
- Les fichiers Android similaires n'ont pas été modifiés.
- Aucun changement Supabase, SQL, RLS ou données de production.
- Aucun test n'a été exécuté.
- GitHub 1 n'a pas été utilisé.
