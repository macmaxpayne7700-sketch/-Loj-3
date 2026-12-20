# Lots 6193–6232 — audit identité cloud et isolation des profils PWA

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`

## Périmètre inspecté

- `src/App.tsx` : restauration cloud, fusion des profils locaux/cloud, autosauvegarde, changement de profil et déconnexion.
- `src/utils/cloudSync.ts` : stockage de session, renouvellement du jeton, requêtes Auth/REST, lecture/écriture/suppression des profils cloud.
- `src/utils/storage.ts` : stockage local des profils et migration depuis l’ancien compte unique.
- `src/components/AccountAccess.tsx` : inscription, connexion et retour d’identité à l’application.
- `package.json` : scripts et possibilités de tests existants.

## Défaut 1 — données locales non cloisonnées par compte

**Constat confirmé dans le code.**

`loadProfileCollection()` lit une collection unique dans localStorage, sans identifiant de propriétaire. Dans `App.tsx`, après connexion de n’importe quel utilisateur, `hydrateProfiles()` charge les profils du compte distant puis fusionne tous les profils locaux qui n’ont pas le même `profile_id`. La collection fusionnée complète est ensuite envoyée par `saveCloudGameProfiles(authUser.id, mergedProfiles)`.

Conséquence : sur un navigateur utilisé successivement par deux comptes, les profils locaux appartenant au premier compte peuvent être ajoutés au cloud du second. Les lignes cloud sont protégées par RLS et l’écriture les rattache à l’ID transmis, mais cette protection ne corrige pas la mauvaise attribution effectuée côté client.

Le même stockage local global est réutilisé après déconnexion ; `signOutCloud()` efface les jetons et l’utilisateur en cache, mais ne sépare ni ne purge la collection de profils.

**Impact : élevé — confidentialité et intégrité des données de profils entre comptes.**

**Pourquoi aucun patch immédiat :** les anciennes collections locales ne portent aucun propriétaire. Une simple clé d’association ajoutée maintenant ne permet pas de savoir à quel compte appartiennent les données déjà présentes sur les appareils. Les importer automatiquement, les attribuer au premier compte connecté ou les effacer pourrait soit divulguer des données, soit faire perdre une migration légitime. Il faut une migration explicite et sûre : stockage local par utilisateur, conservation isolée des données historiques non attribuées et procédure d’import/association contrôlée. Aucun changement de données ou de production n’a été effectué.

## Défaut 2 — renouvellement de session non protégé contre les courses

**Constat confirmé dans le code.**

`refreshSession()` lit le jeton de rafraîchissement courant, attend la réponse réseau puis appelle `saveSession(next)` sans vérifier que la session locale est toujours celle qui a déclenché la requête. En parallèle, `signOutCloud()` peut terminer et effacer la session, ou `signInWithEmail()` peut installer une session d’un autre compte.

Si le renouvellement commencé avant la déconnexion/connexion termine après, il peut réécrire dans localStorage l’ancienne session ou remplacer la nouvelle session. Cela peut réauthentifier localement un compte après déconnexion ou écraser la session du compte nouvellement connecté.

**Impact : élevé — identité de session incohérente, avec risque de mélange des comptes.**

**Correctif recommandé :** ajouter une génération/empreinte de session (identité du refresh token courant) capturée avant l’appel réseau ; n’écrire le jeton renouvelé que si cette génération est toujours active. Invalider/incrémenter cette génération avant toute déconnexion et avant l’installation d’une nouvelle session. Couvrir les permutations refresh→signout, refresh→login autre compte, login→refresh et réponses tardives.

**Pourquoi aucun patch immédiat :** le fencing doit couvrir tous les chemins Auth qui écrivent/effacent la session, pas seulement `refreshSession()`. Un correctif isolé risquerait de masquer la course sans la fermer. Aucun appel Auth n’a été exécuté pendant cet audit.

## Éléments contrôlés

- Les requêtes REST portent le jeton présent dans la session lue par `getValidSession()`.
- La sauvegarde envoie explicitement `user_id` reçu en argument ; le contrôle RLS serveur demeure nécessaire et n’a pas été modifié.
- La suppression cloud filtre par `profile_id` et dépend également de RLS.
- `AccountAccess` transmet l’utilisateur retourné par Auth, mais ne réalise aucune association explicite des profils locaux à cet utilisateur.
- Le stockage local accepte une collection globale et ne vérifie pas l’unicité des identifiants de profil dans ce chemin web.
- Le dépôt expose `build`, `lint` et un test ciblé `test:coach-locales`, mais aucun test spécifique au cloisonnement des comptes ou aux courses Auth n’est défini dans le périmètre examiné.

## Décision du lot

- Deux défauts concrets consignés ; aucun patch de code appliqué, car les corrections exigent une stratégie cohérente de propriété/migration et de fencing Auth.
- Correctifs à planifier avant toute nouvelle extension de synchronisation PWA.
- Tests globaux, lint, build et APK non lancés conformément à la consigne de les différer jusqu’à la fin de tous les lots.
- Aucun changement Supabase, SQL, RLS ou données de production.
- Dépôt GitHub 1 non consulté et non modifié.
