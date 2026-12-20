# Groupe 5513–5552 — audit des calculateurs, de la provenance et des plans de recherche

## Périmètre inspecté
- `model/CalculatorDataPolicy.kt` et tests `CalculatorDataPolicyTest.kt`, `CalculatorDataResolverTest.kt`
- `model/ResearchPlanner.kt` et `ResearchPlannerTest.kt`
- `model/ResearchCatalog.kt` et `ResearchCatalogTest.kt`
- `model/ProgressionCoach.kt` et `ProgressionCoachTest.kt`
- `model/SvSScoreCalculator.kt` et `SvSScoreCalculatorTest.kt`

## Résultats
### Résolution des observations de calcul
- MANUAL n'accepte que les entrées manuelles.
- AUTOMATIC accepte les valeurs manuelles et les observations automatiques validées, mais pas les OCR incertains.
- MIXED donne priorité à un override manuel explicite ; après libération de cet override, le dernier timestamp éligible reprend la main.
- Les divergences à timestamp égal donnent CONFLICT.
- L'historique fusionne les doublons exacts en conservant la meilleure confiance, sans supprimer les provenances distinctes.
- Tests existants couvrent les modes, les conflits, la libération d'override et l'isolation par field key.

### Planificateur de recherche
- Les lignes de niveau sont indexées par clé et les doublons sont rejetés.
- Les prérequis sont inclus avant la recherche cible ; les niveaux intermédiaires sont générés.
- Les prérequis déjà satisfaits par le niveau courant ne sont pas reprogrammés.
- Cycles, lignes manquantes, identifiants invalides et dépassements arithmétiques sont rejetés explicitement.
- Les durées utilisent BigDecimal et les coûts diamants un calcul entier avec arrondi supérieur.
- Les accélérations recherche puis universelles sont consommées dans l'ordre décroissant configuré ; les quantités d'inventaire sont validées non négatives.

### Provenance des catalogues et progression
- Les agrégats des arbres de recherche sont explicitement réservés à l'affichage ; les coûts par niveau/prérequis ne sont pas déclarés importés.
- Le planificateur n'invente pas de coûts individuels en l'absence de lignes vérifiées.
- ProgressionCoach exclut les coûts NEEDS_CONFIRMATION des totaux, ne soustrait que les stocks confirmés et rend inconnues les valeurs confirmées contradictoires au dernier timestamp.
- Le graphe de progression distingue les composants cycliques des étapes simplement bloquées en aval ; le parcours SCC est itératif.

### Score SvS
- Le calcul de score sature à Long.MAX_VALUE au lieu de déborder.
- Le nombre d'unités utilise quotient/reste pour calculer le plafond sans addition risquée.

## Conclusion
Aucun défaut de logique démontré dans les chemins examinés ; aucun patch justifié.
Point fonctionnel à garder visible : le catalogue de recherche ne contient pas encore de lignes de coûts/prérequis par niveau déclarées importées. Le planificateur est un moteur générique alimenté par des lignes vérifiées, pas une base de données complète des recherches du jeu. Les tests existants couvrent déjà plusieurs cas limites arithmétiques et de graphe ; ils devront être rejoués pendant la campagne finale.

## Exécution
Audit statique uniquement. Aucun test, lint, compilation, build, APK ou workflow GitHub Actions exécuté conformément à la consigne. Aucun changement Supabase ou production.
