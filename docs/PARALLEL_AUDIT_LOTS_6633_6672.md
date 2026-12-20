# Groupe 6633–6672 — audit du démarrage et de la résilience de l'interface

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`

## Périmètre inspecté

- `src/main.tsx`
- `src/App.tsx` : initialisation React, hydratation de session/profils, gestion des erreurs, captures en attente et appels API
- `src/utils/storage.ts`
- `src/utils/api.ts`
- `index.html`
- `vite.config.ts`
- `tsconfig.json`

## Constats

### 1. Aucun Error Boundary au niveau racine

Le point d'entrée exécute directement :

```tsx
createRoot(document.getElementById('root')!).render(<App />);
```

Aucun composant Error Boundary n'est présent dans `src/main.tsx` ni dans `src/App.tsx`. Une erreur synchrone de rendu ou de cycle de vie dans l'arbre React peut faire basculer l'arbre concerné vers un écran vide ; il n'existe pas de repli global pour afficher un message compréhensible, proposer un rechargement ou conserver l'accès à une procédure de récupération.

Portée : cela concerne les erreurs de rendu/cycle de vie prises en charge par les Error Boundaries. Les rejets asynchrones et erreurs de gestionnaire d'événement doivent rester traités explicitement et ne seraient pas automatiquement capturés par un Error Boundary.

### 2. Aucun repli `noscript` dans le document HTML

`index.html` fournit le conteneur `#root` et charge `/src/main.tsx`, mais ne contient pas de bloc `noscript`. Si JavaScript est désactivé ou si le navigateur bloque l'exécution des modules, l'utilisateur ne reçoit aucun message expliquant pourquoi l'application n'apparaît pas.

### 3. Gestion des erreurs de stockage partiellement silencieuse

- `loadProfileCollection()` et `loadAccountState()` interceptent les erreurs de lecture/parsing et retournent un état de repli/migration.
- `saveProfileCollection()` et `saveAccountState()` interceptent les erreurs d'écriture et ne remontent pas de résultat à l'appelant.
- Le fallback de `saveAccountState()` retire certaines anciennes miniatures, puis retente une écriture, mais le second échec est ignoré.

Ces comportements évitent un crash sur stockage indisponible, mais le reste de l'application ne peut pas distinguer une sauvegarde réellement persistée d'une sauvegarde échouée. L'utilisateur peut continuer à modifier l'état sans indication visible qu'il n'est plus durablement enregistré. L'audit ne conclut pas que le quota est actuellement dépassé : il identifie une faiblesse de signalement des échecs.

### 4. File de captures IndexedDB : gestion de cycle de vie limitée

Le stockage de captures en attente ouvre la base `loj-pending-captures` et ferme la connexion sur les chemins normaux de succès/erreur des requêtes. Aucun gestionnaire `onblocked` ou `onversionchange` n'a été observé dans l'ouverture de base. Cela peut compliquer la reprise d'une mise à niveau de schéma si plusieurs contextes conservent une connexion ouverte. Aucun blocage réel n'a été reproduit ; ce point reste une amélioration de robustesse à vérifier.

### 5. Contrôles positifs

- Les erreurs de lecture initiale de la file IndexedDB sont interceptées sans empêcher le reste de l'application de s'afficher.
- L'hydratation cloud annule les mises à jour d'état lorsqu'un effet est démonté ou remplacé, via un indicateur `cancelled`.
- Les appels d'analyse vérifient explicitement `response.ok` et la présence de la charge utile d'analyse après décodage JSON.
- Le chargement de capture partagée vérifie `res.ok` et intercepte les erreurs réseau sans interrompre le rendu principal.
- `readApiJson` fournit un message explicite si le serveur renvoie autre chose que du JSON.

## Décision

Aucun patch appliqué dans ce lot. L'ajout d'un Error Boundary, d'un message `noscript` et d'un état visible de sauvegarde nécessite de définir les comportements UX, la stratégie de reprise et les textes traduits dans les langues prises en charge. Une modification rapide sans ces éléments risquerait de créer une récupération trompeuse.

- Correctif de code : aucun.
- Migration Supabase / SQL / RLS : aucune.
- Données de production : aucune modification.
- Tests, lint, compilation, build, APK et GitHub Actions : non exécutés, conformément à la consigne de différer la campagne globale.
- GitHub 1 : non modifié.

## Recommandations de suivi

1. Installer un Error Boundary racine avec écran de récupération et possibilité de rechargement.
2. Ajouter un bloc `noscript` localisé ou au minimum compréhensible.
3. Faire remonter le statut de persistance locale à l'interface, sans confondre échec d'écriture et succès.
4. Compléter la gestion du cycle de vie IndexedDB (`onblocked`, `onversionchange`, fermeture garantie) et ajouter des tests de reprise avant la campagne finale.
