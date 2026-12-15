# Lots 773–792 — restauration cloud sans écrasement et audit identité

Branche : `android/rebuild-from-main`  
Base : `1532435cf09e52fde28d8d7c4bf7771fab1b0a14`

## Travail intégré

- **Lots 773–778 — planificateur de restauration cloud add-only.** Ajout de `planCloudProfileRestore` dans `CloudGameAccountProfilePayload.kt`. Il vérifie l'identifiant du compte propriétaire, l'identifiant stable du profil, la cohérence entre l'ID de ligne et l'ID sérialisé, la limite de 750 000 octets, le modèle et la progression. Les profils déjà présents localement ne sont jamais remplacés automatiquement. Les lignes invalides, appartenant à un autre compte ou dupliquées sont écartées.
- **Lots 779–784 — tests ciblés ajoutés.** `CloudGameAccountProfileRestorePlanTest` couvre le profil local protégé, le rejet d'un autre propriétaire, les doublons cloud et les IDs incohérents. Non exécuté, conformément à la consigne de ne pas lancer les tests avant la fin des chantiers.
- **Lots 785–788 — séparation des données de compte et de joueur.** L'enveloppe cloud `CloudGameAccountProfilePayload` transporte le profil joueur et la progression optionnelle séparément. Le planificateur respecte cette structure et ne fusionne pas automatiquement la progression dans les préférences locales.
- **Lots 789–792 — audit de démarrage et des droits.** `SupabaseAccountCard` affiche l'adresse de session et propose actualisation/déconnexion, mais le composable principal ne déclenche pas encore le chargement cloud des profils. `isAppDeveloper()` est disponible dans le dépôt, sans appel identifié dans le chemin de démarrage inspecté. L'accès développeur reste donc à raccorder au compte authentifié, sans condition sur le rang R1–R5.

## Limites / validations

Ce groupe prépare une restauration sûre, mais ne déclenche pas encore de restauration automatique au login : celle-ci exige une décision d'interface en cas de profil local portant le même ID et un branchement contrôlé dans le cycle de session. Aucun profil local n'est écrasé par ce planificateur.

Aucun changement Supabase/RLS, aucun privilège ajouté. Aucun test exécuté, aucune compilation, aucun Lint, aucune Action GitHub et aucun APK. Pas de validation sur appareil.
