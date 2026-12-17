# Groupe 4853–4872 — correction des restaurations cloud individuelles historiques

## Défaut corrigé
Une sauvegarde cloud historique peut contenir le profil joueur sans progression Coach. La restauration cloud individuelle remplaçait bien le profil, mais ne supprimait pas une ancienne progression locale stockée sous le même `profileId`. Au prochain chargement, cette progression locale pouvait réapparaître alors qu'elle n'était pas présente dans la sauvegarde restaurée.

## Correction appliquée
Dans `restoreCloudPlayerProfile`, le profil, son ownership et l'état Coach sont préparés dans le même `SharedPreferences.Editor`, puis enregistrés par un seul `commit()` :
- si une progression est fournie, son `profileId` est vérifié, puis le contenu est encodé et le marqueur de migration est écrit;
- si la progression est absente, la clé `progression_profile_<id>` est supprimée et `progression_profile_migrated_<id>` passe à true.
Cette règle correspond maintenant à celle de la restauration cloud groupée. La restauration n'importe donc plus une progression orpheline du téléphone.

## Tests ajoutés
Nouveau fichier `CloudProfileRestoreCompatibilityTest.kt` :
- vérifie que le chemin individuel efface la progression en l'absence de bloc Coach et enregistre le marqueur avant le commit atomique;
- vérifie que le chemin groupé conserve la même politique fail-closed.
Les tests sont écrits mais volontairement non exécutés conformément à la consigne de différer la campagne globale.

## Vérifications et limites
- Relecture du code et du test après publication prévue dans le suivi du groupe.
- Aucun test, lint, compilation, build, APK ou GitHub Actions exécuté.
- Aucun changement Supabase, SQL, RLS ou données de production.
- Le défaut distinct de l'historique Gorille global/profil reste ouvert et n'est pas couvert par ce patch.

## Commits
- Correctif : `8aabc15ea999189fad998d70c5de0c76e2942e2e`
- Test : `4bc5f85cf25fe4eb050f3e59234eeafeef9cd6fb`
