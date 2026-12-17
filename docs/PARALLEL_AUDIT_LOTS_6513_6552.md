# Groupe 6513–6552 — durcissement HTTP, confidentialité des réponses et chaîne web

Branche : `android/rebuild-from-main`
Dépôt : `macmaxpayne7700-sketch/-Loj-3`

## Périmètre inspecté

- `server.ts` (création Express, relais de partage, routes API et réponses)
- `vercel.json`
- `api/health.ts`
- `api/[...path].ts`
- `.github/workflows/web-validation.yml`
- `package.json`
- `vite.config.ts`
- `index.html`
- `tsconfig.json`
- `.gitignore`

## Défauts / lacunes confirmés

### 1. Réponse du relais de captures sans politique explicite de non-cache

La route `GET /api/shared-capture/:token` renvoie un objet contenant le MIME type, le nom de fichier et le contenu de l'image encodé en Base64, puis supprime le token du Map serveur. La réponse est construite par `res.json` sans définir `Cache-Control: no-store` ou un équivalent.

Le token est un secret porteur d'accès, transmis dans le chemin URL. La suppression côté serveur empêche une seconde lecture sur l'instance qui a traité la requête, mais ne retire pas une copie éventuelle conservée par un cache HTTP. Il faut donc imposer explicitement une politique non-cache sur la réponse et sur la redirection de remise du token, puis vérifier le comportement sur les déploiements serverless. C'est un risque de confidentialité à traiter ; l'audit n'a pas démontré qu'un cache précis conserve actuellement la réponse.

### 2. Aucun en-tête HTTP de durcissement défini dans Express ou Vercel

Aucun middleware d'en-têtes de sécurité n'est configuré dans `createApp` et `vercel.json` ne contient pas de section `headers`. Aucun réglage explicite n'a été trouvé pour :
- `X-Content-Type-Options: nosniff`
- une politique `Referrer-Policy`
- une politique `Permissions-Policy`
- une politique anti-framing (CSP `frame-ancestors` ou `X-Frame-Options`)
- une Content Security Policy adaptée aux scripts/styles et aux intégrations Gemini/Google Fonts.

L'absence de ces directives dans les fichiers inspectés est confirmée. Elle ne prouve pas qu'aucune protection n'est ajoutée par une couche d'hébergement externe, qui n'a pas été interrogée. Une politique CSP ne doit pas être ajoutée à l'aveugle : elle doit être construite à partir des domaines réellement requis et testée en mode report-only avant application stricte.

### 3. Actions GitHub référencées par tags de version, pas par SHA immuable

Le workflow web utilise `actions/checkout@v4` et `actions/setup-node@v4`. Les workflows Android inspectés utilisent également des références de tags comme `@v4` et `@v7`. Les tags sont pratiques et versionnés, mais ne sont pas des références immuables à un commit. Pour une chaîne de livraison renforcée, les actions tierces doivent être épinglées à leur SHA complet, avec le commentaire de version correspondant et un processus de mise à jour contrôlé.

### 4. Validation web CI limitée au lint TypeScript et au build

`.github/workflows/web-validation.yml` lance `npm ci`, `npm run lint` et `npm run build`, mais ne lance pas `npm run test:coach-locales`, pourtant déclaré dans `package.json`. Le script de test localisé est donc absent de ce gate CI. Ce n'est pas la preuve d'un défaut fonctionnel ; c'est une lacune de couverture du contrôle automatique. Le workflow est actuellement déclenché sur `main`, pull requests vers `main`, ou manuellement, pas sur la branche de chantier.

## Contrôles rassurants

- `npm ci` utilise le lockfile au lieu de résoudre librement les versions lors du workflow.
- Le serveur ne configure pas de CORS permissif dans les fichiers inspectés ; Express conserve donc son comportement same-origin par défaut.
- `vercel.json` fixe le répertoire de sortie `dist` et limite la durée maximale des fonctions API à 60 secondes.
- `.gitignore` exclut les fichiers de secrets et de signature Android usuels (`.env`, keystores, clés, fichiers de propriétés de signature).
- `tsconfig.json` active `noEmit` et exclut `dist`.

## Décision

Aucun patch n'est appliqué dans ce groupe. Les règles HTTP doivent être définies à un seul niveau cohérent (ou explicitement coordonnées entre Express et Vercel) pour éviter les divergences local/serverless. La CSP demande une phase d'observation et des tests de compatibilité. Les SHA des actions doivent être obtenus depuis les dépôts officiels avant remplacement, sans deviner de commit.

## Vérifications finales à ajouter (non exécutées)

- Vérifier que la réponse du relais de capture et la redirection portent `Cache-Control: no-store`, `Pragma: no-cache` si nécessaire, et qu'aucun cache CDN ne conserve la charge utile.
- Vérifier les en-têtes sur l'environnement réellement déployé, pas seulement les fichiers du dépôt.
- Déployer CSP en report-only, collecter les violations, ajuster les sources autorisées, puis tester le flux Gemini, les polices et l'interface.
- Épingler les actions GitHub à leurs SHA complets et documenter la procédure de mise à jour.
- Ajouter `npm run test:coach-locales` au gate web et confirmer le rapport de tests.
- Vérifier que la CI web couvre la branche de chantier avant fusion, sans déclencher le workflow pendant la phase d'audit actuelle.

## Exécution

- Audit statique uniquement.
- Aucun test, lint, build, compilation, APK ou workflow GitHub Actions exécuté.
- Aucune écriture Supabase ou production.
- Aucun changement sur le dépôt GitHub 1.
