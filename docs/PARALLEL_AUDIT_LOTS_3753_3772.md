# Audit parallèle — lots 3753–3772

Branche examinée : `android/rebuild-from-main`
Périmètre : modèles Coach IA, progression, observations de calculateur et ratios de troupes.

## Sources examinées

- `android/app/src/main/java/com/landsofjail/assistant/model/RallyTroopRatio.kt`
- `android/app/src/main/java/com/landsofjail/assistant/model/CalculatorDataPolicy.kt`
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionCoach.kt`
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionPlayerProfile.kt`
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionCatalog.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/ProgressionProfileMigration.kt`

Tests associés consultés :
- `CalculatorDataPolicyTest.kt`
- `CalculatorDataResolverTest.kt`
- `ProgressionCoachTest.kt`
- `RallyTroopRatioTest.kt`
- `ProgressionCatalogTest.kt`
- `ProgressionPlayerProfileTest.kt`
- `ProgressionLegacyStockParsingTest.kt`

## Vérifications effectuées

- Les pourcentages de troupes sont bornés et doivent totaliser exactement 100.
- L'allocation des troupes utilise une arithmétique entière exacte et une répartition déterministe des restes ; les additions du total sont protégées contre le dépassement de `Long`.
- Les observations automatiques incertaines ne deviennent pas des valeurs actives confirmées.
- Les conflits de valeurs confirmées à horodatage égal sont signalés au lieu d'être résolus arbitrairement.
- Le mode mixte conserve la priorité des corrections manuelles explicites.
- L'historique regroupe les doublons de même identité fonctionnelle sans fusionner les provenances distinctes et conserve la meilleure confiance connue.
- Les coûts et durées du Coach saturent à `Long.MAX_VALUE` au lieu de déborder.
- Les prérequis absents, les cycles et les étapes dépendantes bloquées sont distingués.
- Les coûts nécessitant confirmation sont exclus des totaux connus.
- Les liens sources sont limités aux URL HTTP(S) avec hôte et sans identifiants intégrés.
- Les tests consultés couvrent notamment les cycles simples, les dépendances en aval, les stocks localisés et les dépassements numériques.

## Conclusion

Aucun défaut fonctionnel supplémentaire suffisamment démontré n'a été identifié dans le périmètre examiné. Aucun code applicatif ni test n'a été modifié dans ce groupe.

Point de vigilance à conserver pour une revue ultérieure : la détection des cycles dans `ProgressionCoach.calculate` utilise une traversée récursive. Les catalogues actuels et les tests consultés ne démontrent pas de problème en usage normal, mais une entrée artificiellement très volumineuse et cyclique pourrait justifier une version itérative et/ou une limite explicite du nombre d'étapes. Aucun changement n'est effectué sans cas d'usage et test reproductible.

## Validation différée

- Tests unitaires existants : consultés, non exécutés.
- Aucun test global, compilation, lint, build, APK ou workflow GitHub Actions lancé.
- Aucune donnée utilisateur, profil, capture, archive, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- Branche `main` et branches historiques non modifiées.
