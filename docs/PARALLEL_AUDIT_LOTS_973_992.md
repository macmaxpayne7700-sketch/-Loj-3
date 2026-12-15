# Lots 973–992 — preuve de compte cloud vide et audit d’intégration

Branche : `android/rebuild-from-main`  
Base de travail : `2e6e308feb11fe5b1a986eb8adf389fbcae53b04`  
Branche `main` conservée à `592b02bbe25cf575beaa6bb1983b6cbb95f3465a`.

## Lots 973–980 — durcissement de la première association

- **973–975** : remplacement du simple booléen `cloudAccountIsEmpty` par `CloudAccountEmptyProof`, dont le constructeur est privé. Un appelant ne peut plus prétendre qu’un compte est vide en passant simplement `true`.
- **976–978** : ajout de `SupabaseAuthRepository.verifyCloudAccountEmpty(expectedUserId)`. La méthode recharge la liste des profils du compte authentifié, exige une liste réellement vide, puis vérifie que la session correspond toujours au même UUID avant de produire la preuve.
- **979–980** : `claimGuestForNewAccount` exige cette preuve et vérifie qu’elle appartient au même UUID que le compte cible et la session. Une preuve absente ou provenant d’un autre compte bloque l’opération.

## Lots 981–986 — régressions couvertes dans les tests

- Mise à jour des tests de propriété pour utiliser la preuve.
- Vérification qu’un profil historique non revendiqué reste bloqué et doit passer par l’adoption ZIP.
- Vérification qu’une preuve absente bloque la revendication.
- Vérification qu’une preuve liée à un autre compte est refusée.
- Conservation des contrôles de confirmation explicite, d’identité de session et d’empreinte SHA-256 inchangée.

## Lots 987–992 — audit d’intégration et limites restantes

- Le composant `SupabaseAccountCard` est toujours autonome : il ne reçoit pas l’identifiant ni l’instantané du profil actif.
- L’inscription peut renvoyer une réussite sans session (confirmation e-mail requise). Aucun rattachement de profil ne doit se produire dans ce cas.
- Le bouton de sauvegarde cloud filtre déjà les profils qui ne sont pas explicitement possédés par le compte connecté. Il ne faut pas contourner ce garde-fou.
- La méthode de preuve est maintenant disponible dans le dépôt, mais **elle n’est pas encore appelée par le parcours d’inscription ou de connexion**. L’association automatique du profil invité n’est donc pas annoncée comme terminée.
- Les profils historiques non revendiqués doivent toujours utiliser la procédure d’adoption avec ZIP vérifié, confirmation explicite et empreinte stable.
- La synchronisation automatique actuelle reste déclenchée depuis l’interface après sauvegarde locale ; aucune file persistante WorkManager n’a été ajoutée dans ce groupe.
- Aucun changement de schéma, de RLS, de politique Supabase ou de données distantes.

## Vérification

- Relecture statique des trois fichiers modifiés et du parcours Settings/Cloud.
- Tests unitaires modifiés/ajoutés, **non exécutés**.
- Aucun Gradle test, Lint, build, GitHub Actions ou APK lancé, conformément à la consigne de terminer les chantiers avant la campagne finale.
- Aucun test sur appareil.
- `main` n’a pas été modifiée.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/data/ProfileOwnershipRegistry.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/ProfileOwnershipRegistryTest.kt`
- `docs/PARALLEL_AUDIT_LOTS_973_992.md`
