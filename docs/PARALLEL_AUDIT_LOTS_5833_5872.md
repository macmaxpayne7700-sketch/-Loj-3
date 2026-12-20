# Lots d’audit 5833–5872 — Coach / conseils et tableau de bord

## Périmètre inspecté
- `android/app/src/main/java/com/landsofjail/assistant/ui/AdviceScreen.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/AdviceDamageAverageTest.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/DashboardShortcutAccessibility.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/DashboardShortcutAccessibilityTest.kt`

## Résultats — AdviceScreen
- Trial Cage n’autorise que les positions `leader` et `joiner`; le bouton de génération est désactivé pour une position non prise en charge.
- La saisie du ratio Gorilla filtre les caractères non numériques, limite chaque champ à trois chiffres, vérifie chaque part dans 0..100 et exige un total de 100 avant l’enregistrement.
- Les dégâts doivent être positifs et convertibles en Long.
- La moyenne Gorilla accumule les valeurs dans BigInteger afin d’éviter le dépassement Long ; le compteur utilise Math.addExact. Les dégâts négatifs sont rejetés. La moyenne est explicitement arrondie à l’entier inférieur et ce comportement est testé.
- Les comparaisons sont regroupées par gorille, bonus déclaré et ratio ; seules les séries d’au moins deux essais sont affichées.
- Les effectifs issus d’un ratio de conseil ne sont calculés que si la capacité est positive et que le calculateur accepte le ratio ; les erreurs de calcul ne font pas planter l’écran.
- Les tests existants couvrent notamment l’overflow, les valeurs négatives, la moyenne entière, les positions Cage et les sept langues générales.

## Résultats — Dashboard
- Les raccourcis sont des surfaces cliquables exposées comme boutons et fusionnent titre/description dans une seule annonce TalkBack.
- Les statistiques fusionnent titre et valeur dans leur description ; les icônes décoratives sont masquées des lecteurs d’écran.
- Les titres de sections et le titre de bannière sont marqués comme titres sémantiques.
- Le contrôle des réglages de capture expose un état développé/réduit localisé.
- Les grilles passent de deux à trois colonnes pour les raccourcis et de deux à quatre pour les statistiques à partir de 720 dp ; les actions de capture/import passent en colonne sous 420 dp.
- Les fonctions de normalisation couvrent les espaces ordinaires, insécables et idéographiques ; les tests dédiés couvrent plusieurs cas Unicode et sept langues.

## Conclusion
Aucun défaut fonctionnel ou d’accessibilité suffisamment démontré n’a été trouvé dans le périmètre inspecté. Aucun correctif de code n’a été nécessaire. Cette conclusion est limitée aux fichiers et chemins examinés ; elle ne remplace pas un test sur appareils, tailles d’écran et services réels.

## Validation différée
- Aucun test automatisé exécuté.
- Aucun lint, build, compilation, APK ou GitHub Actions exécuté, conformément à la consigne de lancer la campagne globale uniquement après la fin des lots.
- Aucun changement Supabase, SQL, RLS ou production.

## Branche
Dépôt : `macmaxpayne7700-sketch/-Loj-3`
Branche : `android/rebuild-from-main`
