# Audit parallèle — lots 4233–4252

## Périmètre
Objectifs multiples, sélection de priorité, coûts, stocks confirmés, prérequis, cycles et durées du Coach IA.

## Résultat de l'audit
Aucun défaut nouveau suffisamment démontré pour justifier une modification du moteur dans ce groupe. Les règles observées sont cohérentes avec les garanties recherchées :

- Les objectifs possèdent des identifiants uniques au niveau du profil. La sélection du principal renvoie null en cas de plusieurs objectifs marqués principaux au lieu de choisir arbitrairement.
- L'ajout/remplacement d'un objectif conserve l'identité de la priorité existante; la suppression conserve un principal restant ou promeut le premier restant.
- Les identifiants d'étapes du calculateur sont vérifiés comme uniques avant l'indexation.
- Les prérequis absents bloquent l'étape et ses dépendants; ils ne sont pas considérés comme satisfaits.
- Le tri topologique est stable par ordre d'entrée à chaque couche. Les cycles sont isolés par parcours itératifs; les étapes en aval sont bloquées sans être faussement classées dans le cycle.
- Les coûts NEEDS_CONFIRMATION sont exclus des totaux. Les coûts connus sont additionnés avec saturation à Long.MAX_VALUE.
- Seuls les stocks confirmés sont soustraits. Les observations confirmées contradictoires au même horodatage restent inconnues; un OCR incertain plus récent n'efface pas un stock confirmé.
- Les durées ne sont affichées comme total que si toutes les étapes sont complètes et ont une durée connue, sans prérequis manquant, cycle ou blocage; la somme est saturée en cas de dépassement.
- Les sources externes sont filtrées par le contrôle d'URL avant d'être exposées.

## Tests existants examinés
Les tests de modèle couvrent déjà la sélection et la conservation des objectifs, les IDs dupliqués, les prérequis absents, les cycles et leurs dépendants, les coûts incertains, les conflits de stocks, la priorité des confirmations, les débordements de totaux et les durées inconnues. Aucun test redondant n'a été ajouté.

## Modifications
Aucun changement de code ni test supplémentaire dans ce groupe : éviter un patch artificiel en l'absence de défaut reproductible.

## Vérifications et limites
- Sources et tests existants relus sur `android/rebuild-from-main`.
- Aucun test, lint, compilation, build, APK ou workflow GitHub Actions exécuté; campagne globale maintenue en attente conformément à la consigne.
- Aucun changement de données ou de configuration Supabase.

## Conclusion
Le moteur d'objectifs et de calcul des coûts présente déjà des garde-fous adaptés aux cas audités. Les points restant à valider seront couverts par la campagne de tests finale.
