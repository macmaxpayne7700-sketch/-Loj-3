# Lots 538 à 542 — progression, robots et cohérence Alliance

Branche : `android/rebuild-from-main`
Base : `aa9ad61c059ab48b145c42444e66738d90115e1e`

## Lot 538 — propagation des prérequis manquants

**TEST AJOUTÉ — NON EXÉCUTÉ**

Dans `ProgressionCoachTest.kt`, un scénario à trois niveaux vérifie qu'un prérequis absent bloque la racine et tous ses descendants, sans les classer à tort comme membres d'un cycle. Les objectifs bloqués restent marqués inconnus et la durée totale reste inconnue.

## Lot 539 — ordre topologique stable

**TEST AJOUTÉ — NON EXÉCUTÉ**

Un scénario vérifie qu'une étape à deux prérequis attend les deux, que les étapes indépendantes conservent l'ordre d'entrée et que l'étape finale n'est placée qu'après elles.

## Lot 540 — provenance des coûts de progression

**TEST AJOUTÉ — NON EXÉCUTÉ**

Un test vérifie l'agrégation des alias de ressources, la conservation des URLs distinctes et la confiance communautaire lorsqu'un total combine des données vérifiées en jeu et des références communautaires. Les coûts NEEDS_CONFIRMATION restent exclus des totaux, comme couvert par les tests existants.

## Lot 541 — fusion des robots et protection des données manuelles

**AUDITÉ — TESTS EXISTANTS**

La fusion conserve les valeurs manuelles fiables, remplit les champs manquants à partir d'une capture fiable, maintient les robots distincts et ne lève pas les incertitudes sans revue manuelle explicite. Le parseur OCR complet des bonus/compétences reste bloqué tant qu'un corpus anonymisé et annoté n'est pas fourni.

## Lot 542 — identité des requêtes Alliance

**AUDITÉ — TESTS EXISTANTS**

Le garde-fou rejette les résultats asynchrones si le compte ou l'alliance a changé, ainsi que les identités utilisateur non authentifiées. Les tests existants couvrent compte inchangé, changement d'alliance, changement de compte et identité vide. Les essais de concurrence avec réponses réseau retardées et validation RLS réelle restent à faire.

## Bilan et limites

- **FAIT :** trois tests supplémentaires écrits dans `ProgressionCoachTest.kt`.
- **AUDITÉ :** fusion Robot et contrôle d'identité des résultats Alliance.
- **À FAIRE :** exécuter les tests uniquement lors de la phase finale K/N ; tests d'intégration Alliance/RLS et OCR Robot après constitution du corpus.
- Aucun test, lint, build, GitHub Actions ou APK exécuté.
- Aucune donnée joueur, capture, archive cloud, secret ou migration Supabase distante modifiée.
- `main` intact ; K/N réservés.
