# Lots 2993–3012 — validation stricte du registre de propriété des profils

Branche de travail : `android/rebuild-from-main`

## Travail réalisé

- `ProfileOwnershipStore.read()` ne se contente plus de vérifier le préfixe `account:` : chaque marqueur chargé est résolu avec les règles canoniques de `ProfileOwnershipRegistry.ownerOf`.
- Un UUID absent, mal formé ou contenant des espaces supplémentaires fait maintenant échouer la lecture du registre entier en état `corrupt`.
- Ajout d'un test couvrant trois marqueurs invalides et vérifiant le refus de synchronisation ainsi que le refus d'enregistrer un nouveau profil invité lorsque le registre est corrompu.
- Création de `docs/PROFILE_OWNERSHIP_AUDIT.md`.

## Pourquoi

Un registre contenant un marqueur `account:` mal formé pouvait auparavant être lu comme non corrompu, puis être considéré comme invalide au moment de résoudre son propriétaire. Les synchronisations restaient bloquées, mais le statut du registre était incohérent et les opérations suivantes pouvaient échouer plus tard au moment de la persistance. La validation à la lecture applique désormais immédiatement la règle fail-closed.

## Validation

- Test de non-régression ajouté, non exécuté.
- Aucun build, compilation, lint, GitHub Actions ou APK lancé.
- Aucune donnée joueur, capture, compte, session ou donnée Supabase modifiée.
- Les lots représentent le suivi du groupe de travail ; ils ne signifient pas vingt modifications de code indépendantes.

## Suite

Poursuivre les lots 3013–3032 sur la même branche, en gardant la séparation stricte des profils et des comptes.
