# Lots 993–1012 — raccordement de l’inscription au profil invité

Branche : `android/rebuild-from-main`  
Base : `8d4c1a1128546e517b637c4f23e93f3a76c10dc1`  
`main` reste indépendante.

## Lots 993–998 — transmission de la session authentifiée

- Ajout d’un callback `onNewAccountSession` à `SupabaseAccountCard`.
- Transmission du callback à travers `SettingsScreenExtracted` jusqu’à `LandsOfJailApp`.
- Le callback est déclenché après toute connexion ou inscription disposant réellement d’une session authentifiée.
- Une inscription en attente de confirmation e-mail ne déclenche pas l’association immédiatement ; la connexion ultérieure peut reprendre la procédure pour le profil invité.
- Correction complémentaire : si une inscription ne renvoie pas de session, l’écran ne réutilise pas une éventuelle ancienne session locale pour prétendre que le nouveau compte est connecté.

## Lots 999–1007 — confirmation et revendication protégée

- Si le profil actif porte déjà le marqueur `Guest`, l’application présente une confirmation explicite.
- La confirmation affiche une partie de l’identifiant du compte, sans exposer de jeton.
- Après accord, l’application appelle `verifyCloudAccountEmpty`, qui recharge les profils cloud du compte et refuse si un profil existe déjà.
- La revendication se déroule ensuite sous verrou de session et verrou de sauvegarde.
- Le compte authentifié et le profil actif sont recontrôlés.
- L’empreinte SHA-256 du snapshot confirmé est comparée avant écriture.
- Le snapshot courant et le marqueur de propriété sont enregistrés dans une même transaction SharedPreferences.
- Le dialogue reste bloqué pendant la vérification pour éviter une modification concurrente du profil.
- Si le profil est historique/non revendiqué, l’application renvoie vers l’adoption ZIP vérifiée au lieu de le rattacher automatiquement.

## Lots 1008–1012 — audit et limites

- La sauvegarde cloud complète n’est pas déclenchée automatiquement à la fin de l’association : l’utilisateur doit encore lancer la sauvegarde cloud depuis Paramètres. Cela évite de confondre association locale et sauvegarde distante terminée.
- La preuve de compte vide correspond à une lecture fraîche suivie d’une vérification de session ; ce n’est pas une transaction serveur atomique avec une insertion cloud. L’écriture cloud ultérieure conserve donc ses contrôles anti-écrasement et de conflit.
- Le profil principal historique sans marqueur reste volontairement non revendiqué. La voie d’adoption ZIP reste requise pour un profil qui contient déjà des données.
- Aucun Worker WorkManager ni file persistante hors connexion n’a été ajouté.
- Aucun indicateur visuel complet « synchronisé / en attente / conflit / erreur » n’a été ajouté dans ce groupe.
- Aucun changement de schéma, RLS, politique ou donnée distante Supabase.

## Vérification

- Relecture statique des trois fichiers d’interface et du dépôt Supabase.
- Les tests existants de propriété couvrent la preuve cloud vide, les comptes différents, la confirmation et l’empreinte ; ils n’ont pas été exécutés.
- Aucun build Gradle, test, Lint, GitHub Actions, APK ou test sur appareil.
- `main` non modifiée.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/ui/SupabaseAccountCard.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/SettingsScreen.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`
- `docs/PARALLEL_AUDIT_LOTS_993_1012.md`
