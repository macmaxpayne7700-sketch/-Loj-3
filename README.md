# Land of Jail Assistant — Entrepôt central

> **Point d'entrée unique du dépôt.** Cette page indique où se trouve chaque partie du projet et quelle source fait autorité. Elle évite de devoir chercher dans des dossiers et des listes dispersés.

## Sources de vérité

| Besoin | Emplacement faisant autorité |
|---|---|
| Liste des chantiers, priorités et validations | [Issue #5 — REGISTRE MAÎTRE](https://github.com/macmaxpayne7700-sketch/-Loj-3/issues/5) |
| Code Android en développement | `android/` sur `android/rebuild-from-main` |
| Plan de reconstruction depuis main | `docs/ANDROID_REBASE_PLAN_2026-12-10.md` |
| Application web | `src/` et `api/` |
| Backend / serveur | `server.ts` et `api/` |
| Schéma et migrations Supabase | `supabase/migrations/` |
| Workflows GitHub Actions | `.github/workflows/` |

Les issues #1 et #2, l'issue #4, l'issue #3 et les branches d'audit sont des archives ou des références historiques. **L'issue #5 reste l'unique liste active des tâches.**

## Carte du dépôt

### Android — application mobile
Tout le code Android reste dans l'arborescence Gradle standard. Ne pas déplacer les fichiers Kotlin hors de leurs packages sans vérifier les imports, les manifestes, les tests et les chemins de ressources.

- `android/app/src/main/java/.../MainActivity.kt` — démarrage de l'application.
- `.../capture/` — capture d'écran et consentement.
- `.../data/` — accès réseau, migration, sauvegarde et coordination du stockage.
- `.../model/` — modèles métier, progression et politiques de données.
- `.../ocr/` — lecture et interprétation des captures.
- `.../service/` — services Android et détection.
- `.../ui/` — écrans et navigation Compose.
- `android/app/src/test/` — tests unitaires Android.
- `android/app/build.gradle.kts`, `android/build.gradle.kts`, `android/settings.gradle.kts` — configuration Gradle.

### Web
- `src/components/` — composants d'interface.
- `src/data/` — données de jeu.
- `src/i18n/` — traductions.
- `src/types/` — types partagés.
- `src/utils/` — stockage, API et synchronisation.
- `public/` — ressources publiques de l'application.

**Zone web en pause :** ne pas modifier `src/App.tsx` ni `src/components/DashboardView.tsx` sans demande explicite.

### Services et configuration
- `api/` — points d'entrée API.
- `server.ts` — serveur.
- `supabase/migrations/` — migrations SQL.
- `.github/workflows/` — automatisations GitHub.
- `package.json`, fichiers lock et configurations racine — dépendances et outils web.

### Documentation
- `README.md` — cet index central.
- `docs/` — plans et documents de référence.
- Issue #5 — suivi opérationnel et décisions de chantier.

## Règles pour éviter le désordre

1. **Un seul emplacement actif par fonctionnalité.** Pas de copie parallèle d'un même fichier pour faire doublon.
2. **Pas de dossier fourre-tout.** Les fichiers restent dans leur domaine : Android, web, API, Supabase, documentation ou ressources.
3. **Pas de déplacement massif automatique.** Tout déplacement doit être précédé d'une recherche des références, imports, chemins Gradle, URLs, workflows et usages runtime.
4. **Pas de suppression sur simple apparence de doublon.** Comparer le contenu et l'usage avant de supprimer.
5. **Archives séparées du code actif.** Les anciennes branches et issues servent de références ; elles ne sont pas des emplacements de développement.
6. **Données joueurs séparées du dépôt.** Les profils, captures privées et archives personnelles ne doivent pas être rangés dans GitHub.
7. **Toute modification Android se fait sur `android/rebuild-from-main`.** Ne pas toucher à `main` ni aux branches historiques.
8. **Chaque série de travail est rapportée dans l'issue #5.** Indiquer les fichiers concernés, les preuves, le statut, les risques et les tests réellement exécutés.
9. **Quota protégé.** Pas de build ou de workflow Actions sans nécessité et accord ; privilégier l'inspection statique lorsque suffisante.

## Éléments à classer ultérieurement

L'inventaire a repéré à la racine six captures JPG datées du 22 novembre 2026. Elles représentent environ 8,5 Mo au total. Elles restent à leur emplacement : leur contenu, leur utilité et leurs éventuelles références doivent être vérifiés avant tout déplacement. Les captures déjà sous `public/assets/` et `src/assets/` restent à leur emplacement tant que leurs usages ne sont pas audités. Le fichier racine `Image` ne contenait qu'un unique saut de ligne (1 octet) ; il a été supprimé comme placeholder vide. Le `favicon.ico` racine était strictement identique au fichier `public/favicon.ico` (même blob Git) ; seule la copie racine a été supprimée, la version publique conservée.

## État de la réorganisation

- [x] Inventaire récursif de la branche `android/rebuild-from-main`.
- [x] Création de cet index central.
- [x] Supprimer le placeholder racine `Image` après vérification de son contenu vide.
- [x] Supprimer la copie racine du favicon après vérification d'identité avec `public/favicon.ico`.
- [x] Créer `docs/ASSET_INVENTORY.md` avec les 22 ressources visuelles, leurs tailles et leur statut.
- [ ] Vérifier le contenu et les références des six captures isolées à la racine.
- [ ] Classer uniquement les ressources confirmées comme non utilisées ou déplaçables.
- [ ] Poursuivre la centralisation des décisions et statuts dans l'issue #5.

**Important :** cet index est un plan de navigation. Il ne remplace ni les chemins source requis par Android/Gradle, ni l'issue #5 pour le suivi des tâches.
