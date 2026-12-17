# Groupe 6353–6392 — audit installation et partage PWA

## Périmètre inspecté
- `index.html`
- `public/manifest.webmanifest`
- `vite.config.ts`
- `src/main.tsx`
- `server.ts`
- `src/components/ShareCaptureModal.tsx`
- arborescence complète de la branche pour repérer un service worker, une configuration Workbox ou un enregistrement PWA.

## Défauts / limites confirmés

### 1. Icône du manifeste : tailles usuelles d’installation non déclarées
Le manifeste ne déclare qu'une icône JPEG référencée avec `sizes: "1024x1024"`. Il ne fournit aucune entrée distincte 192x192 ou 512x512. L'application peut donc manquer les variantes attendues par les parcours d'installation Chrome/Android et afficher une icône de repli ou une icône de qualité inadéquate selon le lanceur.

**Décision :** pas de modification du manifeste seule. Déclarer 192/512 en réutilisant abusivement le même fichier 1024 serait une métadonnée mensongère. Il faut produire de vraies variantes carrées aux dimensions annoncées, puis référencer leurs chemins et types MIME exacts.

### 2. Aucun service worker / cache applicatif identifié
L'arborescence ne contient pas de service worker, Workbox, plugin PWA ni code d'enregistrement. `src/main.tsx` monte directement React sans enregistrement de worker. Le manifeste rend l'application installable comme raccourci selon le navigateur, mais aucune stratégie de cache applicatif/offline n'est définie par le projet. Une ouverture hors connexion ne peut donc pas être considérée comme prise en charge.

**Décision :** rapport seulement. Ajouter un service worker exige une politique explicite de cache et d'invalidation pour éviter de servir une interface périmée ou de mettre en cache des réponses privées / données de compte. Ne pas ajouter un cache générique sans cette conception.

### 3. Web Share Target
Le manifeste cible bien `POST /api/share-target`, et `server.ts` implémente la route multipart correspondante. Le relais utilise toutefois une Map en mémoire d'instance avec expiration courte. Cette faiblesse de partage multi-instance avait déjà été identifiée dans l'audit serveur antérieur (groupe 6233–6272) ; elle est rappelée ici uniquement comme dépendance connue, sans la compter comme nouveau défaut.

## Fichiers et comportement contrôlés
- `index.html` référence `/manifest.webmanifest`.
- `public/manifest.webmanifest` déclare une seule icône JPEG 1024x1024 et le Share Target.
- `src/main.tsx` n'enregistre aucun worker.
- `vite.config.ts` ne configure aucun plugin PWA ; le plugin local copie seulement les assets non bundlés.
- `server.ts` contient la route Share Target et le endpoint de récupération du jeton.
- La file de captures du modal est séquentielle ; aucun nouveau défaut n'a été établi dans ce périmètre.

## Résultat
- Deux constats nouveaux documentés : variantes d'icône PWA absentes ; stratégie offline/service worker absente.
- Aucun patch appliqué : les corrections nécessitent de vrais fichiers d'icône et une décision produit/sécurité sur le fonctionnement hors ligne.
- Aucun test, lint, build, compilation APK ou workflow GitHub Actions exécuté, conformément à la consigne de différer la campagne globale.
- Aucune écriture Supabase ou donnée de production modifiée.
- Dépôt contrôlé : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main` uniquement. Le dépôt GitHub 1 n'a pas été modifié.
