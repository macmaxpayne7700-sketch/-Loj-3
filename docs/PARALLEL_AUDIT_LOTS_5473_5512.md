# Groupe 5473–5512 — audit du cycle de vie des icônes saisonnières Android

## Périmètre inspecté
- `android/app/src/main/java/com/landsofjail/assistant/SeasonalLauncherIcon.kt`
- `android/app/src/main/java/com/landsofjail/assistant/MainActivity.kt`
- `android/app/src/main/AndroidManifest.xml`
- `android/app/src/test/java/com/landsofjail/assistant/SeasonalLauncherIconTest.kt`
- Ressources `ic_launcher_{winter,spring,summer,autumn}` en drawable et mipmap-anydpi-v26.

## Constats vérifiés
1. Le calcul associe décembre–février à l'hiver, mars–mai au printemps, juin–août à l'été et septembre–novembre à l'automne.
2. Le manifeste déclare quatre activity-alias avec un filtre MAIN/LAUNCHER. L'alias hiver est activé initialement et les trois autres désactivés.
3. `MainActivity.onCreate` et `onResume` appellent `SeasonalLauncherIcon.refresh`, qui calcule le mois local et applique ENABLED à l'alias attendu et DISABLED aux trois autres avec DONT_KILL_APP.
4. Les tests unitaires vérifient les douze mois, les mois invalides et le fait que le sélecteur pur renvoie exactement un alias connu.
5. Les tests ne couvrent pas l'intégration PackageManager/manifeste, ni l'actualisation du lanceur sur un appareil réel.
6. La mise à jour est déclenchée uniquement lorsque MainActivity démarre ou revient au premier plan. Si l'application reste fermée au passage d'une saison, l'icône ne peut être actualisée par ce code avant une prochaine ouverture. Aucun déclencheur système/calendrier indépendant n'a été identifié dans le périmètre inspecté.

## Évaluation
- Aucun défaut de calcul saisonnier démontré.
- Limite fonctionnelle documentée : l'actualisation n'est pas autonome lorsque l'application reste fermée.
- Limite de tests documentée : absence de test d'intégration Android pour les états réels des alias.
- Aucun patch : un changement automatique nécessiterait de définir le comportement attendu et d'ajouter un mécanisme planifié/récepteur avec les contraintes Android de versions, permissions et fiabilité. Il serait disproportionné d'ajouter cela sans exigence produit explicite.

## Suite recommandée
Lors de la campagne finale, ajouter un test instrumenté du manifeste et des états PackageManager, puis décider si l'actualisation à la prochaine ouverture suffit ou si une actualisation autonome est réellement requise.

## Exécution
Audit statique uniquement. Aucun test, lint, compilation, build, APK ou workflow GitHub Actions exécuté, conformément à la consigne de différer la campagne globale jusqu'à la fin des lots. Aucun changement Supabase ou production.
