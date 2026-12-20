# Lots 813–832 — identité de compte, droits développeur et chargement Cloud

Branche : `android/rebuild-from-main`
Groupe précédent : lots 793–812, centralisation des sauvegardes.
Objectif : renforcer la séparation entre le compte Supabase, les droits développeur, les rangs d'alliance et les profils joueurs locaux.

## Lots 813–820 — audit de l'identité et de la propriété

- **813 — Session Supabase** : la session persistée expose un UUID utilisateur et une adresse e-mail ; le compte doit rester le repère d'identité Cloud.
- **814 — Propriété locale** : `ProfileOwnershipStore` et `ProfileOwnershipRegistry` associent les profils synchronisables à un UUID de compte.
- **815 — Synchronisation Cloud** : l'envoi des profils vérifie l'identité de session avant les écritures ; le chargement Cloud exige l'UUID attendu.
- **816 — Restauration Cloud** : la restauration vérifie l'owner cloud et l'utilisateur actuellement connecté avant d'enregistrer le profil et son marqueur de propriété.
- **817 — Conflit de profil** : la restauration ciblée est limitée au même ID de profil après confirmation ; les autres profils locaux sont conservés.
- **818 — ZIP Cloud** : téléchargement vers un fichier temporaire privé, validation SHA-256 et confirmation avant de lancer la restauration locale.
- **819 — Droits développeur** : le dépôt expose `isAppDeveloper()`, qui interroge le RPC Supabase `is_app_developer`.
- **820 — Séparation des rôles** : les droits développeur sont un statut de compte distinct des rangs R1 à R5 de l'alliance. Aucun rang d'alliance n'est utilisé pour accorder le droit développeur.

## Lots 821–828 — changements de code

- **821 — Vérification des droits au compte connecté** : `SupabaseAccountCard.kt` vérifie le RPC `isAppDeveloper` quand l'UUID de session change.
- **822 — Affichage explicite** : l'écran du compte indique « Accès développeur confirmé », « Compte standard », « Vérification… » ou « Droits développeur non vérifiés ».
- **823 — Échec fermé** : si le RPC échoue, l'interface indique que le droit n'est pas vérifié ; elle ne traite pas l'échec comme une autorisation.
- **824 — Protection contre changement de compte** : le résultat n'est affiché que si l'UUID de session est encore celui qui a déclenché la vérification.
- **825 — Chargement Cloud automatique** : à l'ouverture de la carte de sauvegarde, les profils et archives ZIP Supabase sont chargés pour la session courante.
- **826 — Isolation visuelle** : les listes Cloud précédentes sont vidées avant le chargement d'un autre compte ou après déconnexion ; elles ne restent pas visibles pour le nouveau compte.
- **827 — Vérification d'identité après lecture** : les résultats sont appliqués à l'interface uniquement si la session est toujours celle qui a lancé la requête.
- **828 — Actions manuelles conservées** : les boutons de rafraîchissement et de liste restent disponibles pour relancer la lecture à la demande.

## Lots 829–832 — contrôles et limites

- **829 — Pas de restauration automatique** : le chargement automatique ne fait que lister les profils et archives ; il n'importe aucune donnée locale sans action et confirmation de l'utilisateur.
- **830 — Pas de changement Supabase distant** : aucun schéma, RPC, RLS, stockage ou enregistrement distant n'a été modifié.
- **831 — Contrôle statique** : points d'appel et vérification de session inspectés dans les fichiers modifiés.
- **832 — Validation différée** : tests, build, Lint, Actions, APK et vérification sur appareil non exécutés selon la consigne de fin de chantier.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/ui/SupabaseAccountCard.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt`

## Statut honnête

- **Code modifié** : oui. Affichage du statut développeur du compte et chargement automatique des listes de sauvegarde Cloud.
- **Droits développeur** : affichage fondé sur la réponse du RPC existant ; aucun droit n'est accordé par le rang d'alliance. Le comportement serveur et les politiques associées ne sont pas modifiés dans ce groupe.
- **Chargement Cloud** : les listes sont rafraîchies à l'ouverture de la carte et isolées par UUID de session. Les données locales ne sont pas restaurées automatiquement.
- **Tests** : aucun nouveau test ; aucun test exécuté.
- **Build/Lint/APK/appareil** : non exécutés.
- **Supabase distant** : aucune modification.
- **main** : inchangée.

À valider ensuite : connexion, déconnexion, bascule entre deux comptes, session expirée, RPC développeur indisponible, chargement Cloud vide, restauration d'un profil existant et restauration sur un nouvel appareil.
