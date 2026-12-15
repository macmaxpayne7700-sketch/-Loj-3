# Lots 933–952 — liaison inscription / propriété du profil / reprise hors ligne

Branche auditée : `android/rebuild-from-main`
HEAD de départ : `33c8c392c5a1da8567191b2d726e9abc1ad55735`
`main` contrôlée séparément : `592b02bbe25cf575beaa6bb1983b6cbb95f3465a` (inchangée).

## Résultat de l'audit

### 933–938 — parcours d'inscription
- `SupabaseAccountCard` appelle `auth.signUp(email, password)`, puis met à jour la session et traite séparément la création d'alliance / demande d'adhésion.
- Ce parcours ne reçoit pas l'identifiant du profil joueur actif géré par `LandsOfJailApp`.
- Il n'effectue ni liaison de propriété du profil local, ni première sauvegarde complète du profil vers `game_account_profiles`.
- Une inscription peut également réussir sans session immédiate (confirmation d'adresse e-mail) : il ne faut pas déclencher une sauvegarde dans ce cas.

**Statut : absent / à intégrer.** Le flux actuel ne suffit pas pour garantir « sauvegarde cloud automatique dès l'inscription ».

### 939–944 — protections de propriété
- `ProfileOwnershipStore.registerNewGuest` marque explicitement les nouveaux profils comme invités locaux.
- `ProfileOwnershipRegistry.canSync` autorise l'envoi uniquement si le marqueur `account:<UUID>` correspond exactement au compte connecté.
- Les profils existants non marqués restent « legacy non revendiqué » ; ils ne sont pas automatiquement attribués à un compte.
- L'adoption legacy exige une sauvegarde ZIP vérifiée, une confirmation explicite et une empreinte de profil inchangée.
- La restauration cloud ajoute uniquement les profils validés du compte connecté et attribue leur propriété après vérification de session.

**Décision de sécurité :** ne pas contourner ces règles pour faire croire que l'inscription suffit. Une liaison automatique ne doit jamais réclamer silencieusement un profil legacy ou appartenant à un autre compte.

### 945–949 — synchronisation hors ligne durable
- L'autosynchronisation actuelle est exécutée depuis le `LaunchedEffect` d'autosauvegarde après le commit local, avec temporisation de 900 ms.
- Elle ne fonctionne que pour un profil déjà attribué au compte connecté et revérifie la session avant l'envoi.
- En cas d'échec réseau, l'erreur est affichée, mais aucun travail durable de reprise après fermeture ou arrêt du processus n'est actuellement prouvé.
- Le fichier `android/app/build.gradle.kts` ne déclare pas WorkManager et l'arbre de la branche ne contient pas de Worker de synchronisation dédié.

**Statut : absent / à construire.** Une file durable devra stocker des identifiants de profil et une révision locale, jamais de jeton d'accès ; le Worker devra relire le profil courant, revalider la session et la propriété, puis utiliser le compare-and-swap cloud existant. Les erreurs d'authentification ne doivent pas être réessayées indéfiniment.

### 950–952 — conservation des commandes manuelles
- Les interfaces ZIP local et Cloud existantes restent en place.
- Ce groupe n'a supprimé ni déplacé les commandes d'import/export.
- Aucun changement de schéma, de RLS ou de données Supabase n'a été effectué.

## Actions de ce groupe
- Audit ciblé du flux inscription, de l'identité de session, du registre de propriété, de l'autosynchronisation et des dépendances Gradle.
- Aucun changement de production : l'implémentation automatique immédiate sans callback d'identité du profil et sans politique d'adoption explicite risquerait de rattacher les mauvaises données.
- Aucun test, build, Lint, workflow Actions ou APK lancé, conformément à la consigne de terminer les chantiers avant la validation globale.
- `main` non modifiée.

## Prochain groupe 953–972
1. Concevoir un contrat explicite de liaison compte ↔ profil actif après inscription/connexion, en distinguant compte neuf, compte existant, confirmation e-mail en attente et profil legacy.
2. Prévoir une première sauvegarde uniquement après vérification que le compte cloud ne possède pas déjà un profil incompatible et que le profil local a été explicitement attribué.
3. Ajouter une file WorkManager persistante avec contrôle de session/propriété à l'exécution, déduplication et reprise réseau.
4. Ajouter un état visible : synchronisé, en attente, conflit ou erreur ; conserver import/export manuel.
5. Écrire des tests unitaires pour les transitions d'identité et les scénarios hors ligne avant toute validation globale.
