# Lots 7433–7512 — course entre chargements de fiches héros

## Périmètre
Inspection statique de `src/components/HeroesView.tsx`, en particulier l’ouverture du catalogue, le chargement asynchrone des détails, la fermeture de la fiche et les états de chargement/erreur.

## Défaut confirmé
La fonction `openDetails(slug)` lance une requête `POST /api/heroes/enrich`, mais ne rattache pas sa réponse au héros encore sélectionné.

Scénario reproductible à partir du code :
1. l’utilisateur ouvre la fiche A ;
2. avant la réponse, il ouvre la fiche B ;
3. la réponse A arrive après celle de B ;
4. la réponse A peut remplacer les détails de B, et son `finally` peut aussi couper l’indicateur de chargement de B.

Le même problème existe si la fiche est fermée pendant la requête : la réponse tardive continue à modifier les états de détail/erreur après fermeture.

## Correctif publié
Correctif minimal dans `src/components/HeroesView.tsx` : compteur de requête via `useRef`, invalidation lors de la fermeture, et garde des mises à jour de succès/erreur/finally pour ne conserver que la requête la plus récente. Le code est publié sur la branche de travail. Le correctif n’a pas encore été exécuté ni validé par les tests.

## Autre constat
Le catalogue et l’enrichissement utilisent actuellement `lang=fr` / `language: 'fr'` en dur. Ce point est une limitation fonctionnelle visible, mais n’est pas corrigé ici car `HeroesView` ne reçoit pas la langue active en propriété ; il faut propager proprement le choix de langue depuis `App`.

## Validation et limites
- Inspection statique uniquement.
- Aucun test, lint, build, compilation, APK ou workflow lancé.
- Aucun changement Supabase ou production.
- Aucun dépôt autre que `macmaxpayne7700-sketch/-Loj-3` n’a été modifié.
