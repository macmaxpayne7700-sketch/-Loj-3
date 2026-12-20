# Groupe 7593–7672 — robustesse des actions externes des paramètres Android

## Périmètre
- `SettingsScreen.kt` : sélection de langue, accès compte, sauvegardes/restaurations, boutique GamerMall, permissions et détection.
- `MainActivity.kt` : cycle de vie, réception des intents de partage et notifications, synchronisation au retour au premier plan.
- `AndroidManifest.xml` : permissions, composants exportés et filtres d'intent.
- `DashboardView.tsx` : contrôle complémentaire des interactions visibles et des sélecteurs.

## Constat
Le lien GamerMall est une URL HTTPS fixe et explicite, ouverte par un intent Android `ACTION_VIEW`. Le domaine et le chemin ne sont pas fournis par une entrée utilisateur. En revanche, l'appel direct à `startActivity` ne traitait pas le cas où aucun navigateur ou gestionnaire compatible est installé : Android peut alors lever `ActivityNotFoundException`, sans retour compréhensible dans l'écran Paramètres.

## Correctif publié
Le lancement du lien est maintenant protégé par une capture ciblée de `ActivityNotFoundException`. Si aucun gestionnaire n'est disponible, un message localisé est affiché dans les sept langues Android (FR/EN/DE/TR/RU/ZH/IT). L'URL et le comportement normal d'ouverture restent inchangés.

Commit : `a9b50e97f9330c690afaab49bd64916c110b13a5`.

## Autres contrôles
- Le sélecteur de langue Android utilise les valeurs de l'enum `AppLanguage` et ferme son menu après sélection.
- Les filtres Manifest ne déclarent pas de deep link arbitraire pour la boutique.
- Le partage d'images est limité au type MIME image/* dans le filtre étudié.
- Aucun défaut supplémentaire suffisamment démontré dans les autres chemins consultés ; les opérations de sauvegarde/restauration nécessitent une campagne d'essais intégrée après la fin des lots.

## Validation et limites
- Modification et lecture du fichier après publication vérifiées.
- Aucun test automatisé, lint, build, compilation Android, APK ou workflow Actions exécuté.
- Aucun changement Supabase ou production.
- Dépôt : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`.
- GitHub 1 non modifié.
