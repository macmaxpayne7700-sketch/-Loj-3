# Lot 678 — verrouillage de l'identité à l'authentification Supabase

Branche : `android/rebuild-from-main`

## Défaut corrigé
Le chemin de connexion acceptait une réponse contenant access_token et refresh_token même si l'identifiant utilisateur était vide ou mal formé. Une telle session pouvait être persistée sans identité fiable. Le renouvellement reprenait aussi l'identifiant précédent si le champ user.id était absent, mais ne rejetait pas explicitement un user.id différent renvoyé dans la réponse.

## Correction
- Ajout de `isValidSupabaseUserId` : un identifiant destiné à être persisté doit respecter le format UUID.
- Avant de persister une session issue de sign-in/sign-up, rejet explicite d'une identité absente ou invalide.
- Pendant refresh, vérification que l'identité existante est un UUID et que tout user.id renvoyé correspond au compte initial. Un objet user absent reste compatible avec la conservation de l'identité initiale.
- Ajout de `SupabaseSessionIdentityValidationTest` pour les UUID invalides, la réponse refresh d'un autre compte et l'absence de user object.

## Vérification et limites
**TEST ÉCRIT, NON EXÉCUTÉ.** Le code et le test ont été publiés puis doivent encore passer dans la phase de tests autorisée. Aucun appel réseau Supabase, aucune migration, aucune donnée distante ou locale modifiée par ce lot. Aucun build, lint, workflow Actions ou APK lancé. `main` intacte.
