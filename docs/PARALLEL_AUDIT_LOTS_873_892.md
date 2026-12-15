# Audit parallèle — lots 873 à 892

Branche : `android/rebuild-from-main`
Base : `a4f4ac24a1448e4069dfa9f2f0553dabbba338a6`
Commit de code : `9691d35079960a2e038dd1093cf849fea4381eb5`

## Lots 873–878 — état du compte et droits développeur

Inspection de `SupabaseAccountCard.kt` :
- l'adresse e-mail du compte connecté est affichée ;
- le statut développeur est demandé via le RPC `is_app_developer` ;
- le résultat est appliqué uniquement si le même identifiant de compte est toujours connecté ;
- une erreur de vérification reste un état « non vérifié », et n'accorde aucun droit.

Correction intégrée : le bouton « Actualiser » actualisait la session, mais ne relançait pas nécessairement la vérification développeur lorsque l'identifiant du compte restait identique. Il actualise maintenant aussi le statut développeur, puis vérifie à nouveau l'identifiant de session avant d'appliquer le résultat.

Une explication visible précise que les droits développeur appartiennent au compte connecté et ne sont pas accordés par les rangs d'alliance R1 à R5.

## Lots 879–886 — séparation des données

Audit des responsabilités :
- session Supabase : identité et propriétaire Cloud ;
- identifiant de profil joueur : sépare plusieurs profils appartenant au même compte ;
- `game_account_profiles` : sauvegardes complètes privées par compte ;
- `player_profiles` : fiche de roster publique/partagée de l'espace alliance, limitée au pseudo, à la puissance et aux résumés ;
- `is_app_developer` : contrôle d'accès développeur indépendant du rang d'alliance.

La sauvegarde complète reste la source de transfert entre appareils. La fiche de roster d'alliance ne doit pas servir à reconstruire un profil complet.

## Lots 887–892 — limites du flux actuel

- La carte compte affiche l'e-mail connecté et le statut développeur.
- La carte Cloud charge la liste des profils et archives lorsque la carte est ouverte, selon l'audit des lots 813–832.
- La restauration groupée des profils manquants reste explicite et additive.
- La synchronisation d'un profil existant est maintenant protégée par compare-and-swap (lots 853–872).

À terminer dans les prochaines séries :
- afficher dans un même bandeau le compte connecté ET le profil joueur actif, avec des libellés sans ambiguïté ;
- proposer un écran de comparaison de deux révisions Cloud/locales avant résolution d'un conflit ;
- vérifier le parcours réel après connexion sur installation neuve : récupération, sélection du profil et rafraîchissement des données ;
- vérifier les données alliance (serveur, tag, rang) sans les confondre avec le rôle développeur.

## Validation

- Code modifié : actualisation du statut développeur avec la session.
- Inspection statique : flux de session, RPC développeur, séparation des tables et affichage compte.
- Aucun test exécuté, aucun build, aucun Lint, aucune Action GitHub et aucun APK.
- Aucune modification du schéma, des politiques RLS ou des données distantes Supabase.
- `main` non modifiée.
