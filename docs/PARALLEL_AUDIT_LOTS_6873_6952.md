# Lots 6873–6952 — robustesse des appels au wiki externe et validation de l’enrichissement héros

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`  
Type : audit ciblé du serveur web, sans appel externe ni changement de production.

## Périmètre inspecté

- `server.ts` : `fetchLocalizedHeroCatalog`
- `server.ts` : `fetchHeroWikiDetailsByName`
- `server.ts` : `POST /api/heroes/enrich`
- `server.ts` : `GET /api/heroes/catalog`
- Middleware JSON Express et limites de corps déjà déclarées.

## Défauts confirmés

### 1. Le délai de 8 secondes ne couvre pas la lecture du corps HTML — priorité moyenne

Les deux fonctions d’accès au wiki créent un `AbortController` et un timer de 8 secondes autour de `fetch()`, mais effacent le timer immédiatement après réception des en-têtes HTTP. La lecture du corps (`await resp.text()`) intervient ensuite, sans timer actif ni plafond de taille.

Conséquences possibles :
- une réponse amont qui envoie ses en-têtes puis ralentit ou bloque le flux peut immobiliser la requête serveur au-delà des 8 secondes annoncées ;
- un document HTML anormalement volumineux peut être entièrement chargé en mémoire avant son analyse par expressions régulières.

Les URL sont construites sur le domaine fixe `lojwiki.com` et le slug vient du catalogue, ce qui réduit le risque SSRF ; le défaut constaté porte sur le budget de lecture et de mémoire.

**Correction à prévoir :** conserver l’AbortController jusqu’à la fin de lecture, appliquer un délai global et une limite stricte d’octets au flux de réponse avant décodage. Ajouter des tests de réponse lente, de flux interrompu et de corps dépassant le plafond.

### 2. Le point d’entrée enrichissement ne valide pas les éléments du tableau — priorité moyenne

`POST /api/heroes/enrich` vérifie seulement `Array.isArray(names)`, puis transmet directement jusqu’à 30 éléments à `fetchHeroWikiDetailsByName`. La fonction appelée exécute `heroName.normalize('NFD')` et suppose donc que chaque valeur est une chaîne. Un tableau contenant un objet, un nombre ou `null` fait rejeter la promesse et transforme toute la requête en HTTP 500, au lieu d’ignorer l’entrée invalide ou de retourner une erreur de validation explicite.

La route ne borne pas non plus la longueur individuelle des noms. Le corps JSON global est plafonné à 15 Mo, mais une valeur très longue peut quand même entraîner une normalisation et plusieurs traitements de chaînes inutiles.

**Correction à prévoir :** filtrer les valeurs de type chaîne, supprimer les chaînes vides, limiter la longueur par nom et borner le nombre d’entrées après filtrage. Répondre proprement en 400 si le contrat global est invalide, ou ignorer les entrées invalides selon la règle métier choisie. Ajouter des tests pour `null`, objet, nombre, chaîne vide et chaîne géante.

## Contrôles positifs

- Les langues sont ramenées à une liste fermée avant la construction des URL.
- Le nom de héros est normalisé puis comparé strictement au catalogue ; aucune correspondance partielle n’est utilisée.
- Les URL de détail sont reconstruites à partir d’un slug de catalogue, sur un hôte fixe.
- Les réponses HTML ne sont pas injectées directement comme HTML dans l’interface : les champs extraits sont convertis en données.
- Le middleware JSON Express impose déjà une limite de corps globale de 15 Mo.
- Le catalogue et les détails sont mis en cache côté serveur pendant 30 minutes.

## Décision de ce lot

Aucun patch appliqué : la lecture bornée des réponses HTTP doit être implémentée comme un helper partagé et couverte par tests de flux, et le contrat de réponse pour les éléments invalides doit être décidé explicitement. Les deux défauts sont documentés sans modifier le comportement utilisateur à l’aveugle.

## Validation

- Lecture statique du code source GitHub.
- Aucun test, lint, build, compilation, APK ou workflow GitHub Actions exécuté, conformément à la consigne d’attendre la fin de tous les lots.
- Aucun appel de production au wiki, aucune écriture Supabase et aucune modification de données/configuration.
- Aucun changement dans le dépôt GitHub 1.
