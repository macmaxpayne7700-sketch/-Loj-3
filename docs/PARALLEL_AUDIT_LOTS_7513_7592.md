# Groupe 7513–7592 — propagation de la langue dans le catalogue des héros

## Périmètre contrôlé
- `src/App.tsx` : langue active du profil et montage de `HeroesView`.
- `src/types/game.ts` : union `AppLanguage`.
- `src/components/HeroesView.tsx` : chargement du catalogue et enrichissement des fiches.
- `server.ts` : contrats `/api/heroes/catalog` et `/api/heroes/enrich`, langues acceptées et récupération localisée du wiki.

## Défaut confirmé
Le serveur sait déjà traiter les langues `fr`, `tr`, `ru`, `zh`, `de`, `en` et `it`. En revanche, le composant héros imposait `fr` dans les deux appels réseau et ne recevait pas la langue active du profil. Le catalogue et les détails restaient donc français après changement de langue.

## Correctif publié
- Ajout de la prop typée `language: AppLanguage` à `HeroesView`.
- Transmission de la langue active par `App.tsx`.
- Chargement du catalogue avec `?lang=${language}`.
- Rechargement du catalogue lorsque la langue change.
- Transmission de la même langue à `/api/heroes/enrich`.

Commits :
- `afa320317c0e1a4975f81aad90e3fed071498684` — composant héros.
- `8c9b5542acd4af0ad58af310629c58b0131b60a8` — branchement depuis App.

## Limites restantes
Les libellés, textes d’aide, messages d’erreur et placeholders visibles dans `HeroesView` sont encore écrits directement en français. Ce correctif localise les données du catalogue et des fiches wiki ; il ne prétend pas traduire toute l’interface de l’écran. Un chantier i18n UI dédié reste nécessaire.

## Validation
- Contrôle statique des chemins de langue et du contrat serveur effectué.
- Aucun test automatisé, lint, build, compilation Android, APK ou workflow Actions lancé, conformément à la consigne d’attendre la fin des lots.
- Aucun changement Supabase ou production.
- Dépôt utilisé : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`.
- Dépôt GitHub 1 non modifié.
