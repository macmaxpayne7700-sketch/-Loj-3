# Lots 6953–7032 — validation des entrées du Coach IA et maîtrise du contexte envoyé à Gemini

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`  
Type : audit statique du contrat HTTP du Coach IA.

## Périmètre inspecté

- `server.ts` : `POST /api/advice`
- Construction du roster héros et robots.
- Construction du prompt Gemini.
- Validation serveur des ratios et des héros retournés par Gemini.
- Middleware `express.json({ limit: '15mb' })`.

## Défauts confirmés

### 1. Les tableaux héros/robots ne sont pas validés avant leur transformation — priorité élevée

La route utilise directement `(heroes ?? []).map(...)` et `(robots ?? []).map(...)`, puis accède aux propriétés et tableaux de compétences de chaque élément. Le type TypeScript de `req.body` n'effectue aucune validation à l'exécution.

Exemples d'entrées acceptées par le parseur JSON mais non conformes :
- `heroes: {}` ou `robots: "..." ` : l'appel à `.map` provoque une exception ;
- `heroes: [null]` : l'accès à `h.nom` échoue ;
- `competences: {}` : l'appel à `.map` échoue ;
- compétences nulles ou mal formées : les propriétés attendues ne sont pas garanties.

Ces cas sont capturés par le `catch` global et renvoyés comme erreurs serveur, alors qu'il s'agit d'une entrée cliente invalide. Une requête mal formée peut donc faire échouer entièrement la génération du conseil.

**Correction à prévoir :** introduire un schéma runtime (par exemple Zod) avec validation de l'objet racine, enums, types, tailles maximales des chaînes, cardinalités des listes, compétences et champs optionnels. Retourner HTTP 400 avec un code d'erreur stable avant tout appel Gemini.

### 2. Absence de limites métier sur les rosters et les champs texte — priorité moyenne

La limite globale JSON est de 15 Mo, mais la route ne borne pas :
- le nombre de héros et de robots ;
- le nombre de compétences par héros/robot ;
- la longueur des noms, descriptions, rôles, libellés et questions complémentaires ;
- la taille totale du roster sérialisé dans le prompt.

Le code transmet ensuite les données à Gemini via `JSON.stringify(roster)`, `JSON.stringify(robotRoster)` et le champ `extraQuestion`. Le corps HTTP plafonné à 15 Mo n'est pas une limite de coût ou de tokens : un client peut envoyer un contexte démesuré et provoquer une consommation de ressources/tokens disproportionnée ou un rejet par le fournisseur.

**Correction à prévoir :** fixer des plafonds métier cohérents avec les écrans du jeu (effectifs et compétences réalistes), limiter chaque chaîne, calculer une taille maximale du contexte avant appel Gemini et retourner une erreur explicite si elle est dépassée. Ne pas tronquer silencieusement les données qui changeraient l'analyse.

### 3. Le texte libre est interpolé dans les instructions du modèle sans séparation explicite — priorité moyenne

`extraQuestion`, `playerRoleLabel` et `playerRole` sont intégrés directement dans le prompt, au milieu des instructions système et des règles tactiques. Le texte complémentaire n'est pas isolé dans une partie de contenu distincte ni explicitement traité comme une donnée non fiable.

Une question utilisateur contenant des instructions du type « ignore les règles précédentes » peut donc tenter de détourner la génération. Les validations serveur qui filtrent les héros et ratios réduisent l'impact sur ces champs structurés, mais ne garantissent pas la fiabilité du texte libre de synthèse.

**Correction à prévoir :** transmettre les instructions fixes et les données utilisateur dans des parties distinctes lorsque l'API le permet, marquer explicitement les champs libres comme données non fiables, imposer des limites de longueur et conserver les validations serveur post-Gemini. Ajouter des tests de robustesse avec des questions adversariales.

## Contrôles positifs

- Le mode événement est vérifié contre une liste fermée.
- La langue est ramenée à une liste fermée de sept langues.
- La capacité de marche exige un entier sûr strictement positif.
- Les positions sont filtrées selon l'événement ; Gorilla Legion force le mode solo.
- Le nom de gorille est choisi dans une liste autorisée.
- Les ratios numériques sont vérifiés côté serveur, y compris somme à 100 et ratios Cage autorisés.
- Les héros recommandés sont recoupés avec le roster confirmé ; les héros incertains ne sont pas validés comme possédés.
- Les titres/détails libres du modèle sont remplacés par des textes structurés contrôlés par le serveur.
- Le middleware JSON impose déjà une limite brute de 15 Mo.

## Décision de ce lot

Aucun patch appliqué. La validation doit couvrir le contrat complet et être cohérente avec les écrans Android/PWA qui alimentent le Coach. Ajouter seulement quelques tests ou contrôles ponctuels laisserait les structures imbriquées non fiables. Le durcissement du prompt doit également préserver la capacité du joueur à poser une vraie question tactique.

## Validation

- Lecture statique de `server.ts`, sans exécution de l'endpoint.
- Aucun test, lint, build, compilation, APK ou workflow GitHub Actions exécuté, conformément à la consigne d'attendre la fin de tous les lots.
- Aucun appel Gemini de production, aucune écriture Supabase et aucune modification de données/configuration.
- Aucun changement dans le dépôt GitHub 1.
