# Local game-profile isolation audit and migration plan

Audit date: 2026-12-09  
Working branch: `audit/ameliorations-android`

## Scope and evidence

This audit follows the local game-profile lifecycle across app startup, profile switching, cloud sync, sign-out, and profile deletion. It is intentionally a design/audit change only: the current implementation has no safe account-switch migration boundary, so an isolated key rename would risk losing offline data or associating the wrong profile with a cloud account.

### Confirmed findings

1. **The local profile collection is device-global, not Supabase-user-scoped.** `LandsOfJailApp.kt` reads and writes `local_game_profiles_v1`, `active_game_profile_v1`, and `local_game_profiles_backup_v1` from the single SharedPreferences file `lands_of_jail_account_v1`. Legacy player data (alliance workspace, analyses, heroes, resources, robots, event records, power) is in the same preference namespace.
2. **The auth session is stored separately.** `SupabaseAuthRepository` persists the current encrypted session in `loj_secure_auth_v1`. The local profile namespace does not include or verify that session's `user_id`.
3. **Sign-out clears only auth preferences.** `signOut()` attempts best-effort FCM token cleanup and then clears `loj_secure_auth_v1`; it does not switch, lock, clear, or re-key the local game-profile data. This is compatible with offline use, but leaves the previous account's profile set active on the device.
4. **Cloud fetch/write is correctly filtered by the current authenticated user.** `fetchGameAccountProfiles()` filters by `user_id=active.user_id`; `syncGameAccountProfile()` writes that same authenticated user ID. The server-side account scoping does not protect the device-global local merge that happens before/after those calls.
5. **The sync merge can cross account boundaries.** The UI merges the complete device-global `localProfiles` list with the current account's remote profiles by `profile_id`, then uploads every local item missing from or newer than that account's cloud list. If another Supabase account signs in on the same device, the previous account's local profiles can therefore be uploaded to the newly signed-in account. Matching profile IDs can also cause one account's cloud state to replace a different account's local state.
6. **The local backup has no recovery path in the inspected code.** Before sync, the app writes `local_game_profiles_backup_v1`; no corresponding read/restore path was found in the app source. A backup being written is not yet a tested recovery mechanism.
7. **Profile deletion is local-only and has no cloud tombstone.** The UI removes the local profile but explicitly leaves remote backups. A later fetch can reintroduce the remote profile. This is consistent with the current UI message, but not with a permanent delete expectation.
8. **Profile-scoped auxiliary preferences are separate files.** Routine timers and development tracker values use `offline_routine_<profileId>` and `development_tracker_<profileId>`. The deletion flow does not clean these stores; deleting then recreating/restoring a profile with the same ID can expose stale auxiliary state.
9. **Concurrent profile edits and sync are not serialized as one transaction.** UI state can change while a cloud sync is in flight; the merge can then replace the local list or restore an older snapshot. The pre-sync backup helps preserve a copy but is not automatically recoverable.

## Risk assessment

- **High:** local data from account A can be uploaded to account B after account switching.
- **High:** account B's cloud state can be merged into the shared local profile list and then displayed while another profile is active.
- **Medium:** a profile deleted locally can reappear from cloud on a later sync.
- **Medium:** a profile ID reused after deletion can inherit stale routine/development preferences.
- **Medium:** an in-flight sync can overwrite newer local edits.
- **Unproven:** server-side RLS may prevent cross-user reads/writes, and the repository methods explicitly filter user IDs; this audit does not claim a Supabase RLS bypass. The cross-account risk is in the client-side local collection and upload selection.

## Safe implementation plan

Do not solve this by simply adding the current user ID to a SharedPreferences key. Existing installations have unowned legacy data and the app currently loads state before establishing an account-bound profile namespace. A key change without a staged migration could make valid offline profiles appear lost.

1. **Introduce an explicit local owner state.** Store a durable owner marker for each local profile set: guest/unclaimed or a validated Supabase UUID. Never infer ownership from profile name, email, alliance ID, or profile ID.
2. **Separate guest and account namespaces.** Keep pre-existing local data in a recoverable legacy/guest namespace. Use a user-scoped namespace for authenticated profile sets and their auxiliary routine/development data. Do not copy legacy data into an account automatically.
3. **Require explicit adoption for legacy data.** When a signed-in user encounters unclaimed profiles, offer a deliberate import/adopt action. Before adoption, show the profile names/count and preserve a verified backup. Bind only the selected profiles to the current UUID. Never silently adopt all local profiles on login.
4. **Gate every sync by owner.** Capture the authenticated UUID at sync start; verify it is unchanged before merging and before each upload. Upload only profiles whose owner marker equals that UUID. If session changes or owner is missing/mismatched, abort without modifying local or remote data.
5. **Make sign-out/account switch a state transition.** Stop or invalidate in-flight sync, detach the visible account-scoped state, return to guest/unclaimed mode, and never delete account data merely because the user signs out.
6. **Make backups recoverable and attributable.** Store backup schema, owner UUID, profile IDs, creation time, and checksum/version. Add a validated restore flow that refuses a different owner unless the user explicitly exports/imports the data.
7. **Add deletion tombstones and clear semantics.** Distinguish “remove from this device” from “delete cloud copy.” For cloud deletion, use a server-side owner-scoped tombstone/soft-delete and reconcile it during sync so a remote row cannot silently resurrect. Keep hard deletion separate and explicit.
8. **Clean auxiliary stores only after successful local deletion.** Remove routine/development keys for the exact profile ID, while retaining a recoverable backup until the user confirms the deletion is complete.
9. **Serialize edits and sync.** Use a per-owner/profile mutex or revision-based compare-and-swap. Never apply a fetched cloud snapshot over local edits newer than the sync's captured revision.
10. **Add tests before enabling migration.** Cover A→sign-out→B, B→sign-out→A, guest→A explicit adoption, missing/invalid owner, interrupted migration, backup restore, profile delete/tombstone/no resurrection, same profile ID across two users, auxiliary-store cleanup, and local edit during sync.

## Implementation decision

No production behavior was changed in this audit. The current flow needs a coordinated migration and UI state transition, not a local patch. Keep the existing data untouched until the owner-aware migration, recoverable backup, and account-switch tests are implemented together.

## Compléments de vérification — parcours connexion et limites de preuve

Une seconde lecture du parcours d'authentification confirme deux points supplémentaires :

10. **La connexion ne bascule pas l'espace local vers un propriétaire de compte.** Après succès de `signIn` ou `signUp`, l'écran met à jour son état de session, mais ne re-cloisonne pas les profils locaux ni les préférences joueur déjà chargées. Le flux d'inscription peut aussi enregistrer les informations joueur/serveur/alliance dans `lands_of_jail_account_v1` avant la réponse d'authentification. Cela confirme que ces données restent device-globales et que le simple changement de session n'est pas une frontière d'isolation.
11. **La déconnexion ne remet pas l'écran principal en mode invité.** Le callback de déconnexion met `session = null` et affiche un message, mais ne déclenche pas de transition explicite du profil actif, de la liste locale ou des états joueur vers un espace invité séparé. Il faut donc traiter la déconnexion et la connexion suivante comme une transition atomique dans la future migration.
12. **La preuve RLS des profils cloud reste incomplète dans ce dépôt.** L'arborescence des migrations versionnées ne contient pas de migration créant ou configurant explicitement la table `game_account_profiles`. Le code client filtre bien par `user_id`, mais cette inspection du dépôt ne permet pas de confirmer la politique RLS réellement déployée dans Supabase. Ne pas conclure à une faille serveur; demander/inspecter le schéma et les politiques du projet avant de modifier le sync.

### Ordre de traitement confirmé

- Priorité 1 : établir une frontière d'état entre invité et UUID authentifié, avec une transition unique connexion/déconnexion/changement de compte.
- Priorité 2 : verrouiller le sync sur l'UUID et une révision locale capturés au démarrage; annuler toute fusion si la session ou la révision change.
- Priorité 3 : fournir une adoption explicite des profils historiques et une restauration de sauvegarde testée avant toute migration destructive.
- Priorité 4 : vérifier les politiques RLS réellement installées pour `game_account_profiles` et documenter leur migration source avant de conclure sur la sécurité serveur.

Aucun changement de comportement ni de données n'a été appliqué pendant ce complément d'audit. Le suivi des achats du tableau de bord reste bloqué tant que le stockage n'est pas lié de façon sûre au propriétaire du profil.


## Plan d'implémentation découpé en lots vérifiables

Cette section transforme les risques observés en ordre de livraison. Elle ne modifie pas encore le comportement de l'application.

### Lot A — modèle d'appartenance local (sans migration automatique)

- Ajouter un modèle pur Kotlin décrivant les états `UNCLAIMED_LEGACY`, `GUEST`, `ACCOUNT(userId)` et `INVALID`.
- Règles : UUID Supabase obligatoire pour l'état ACCOUNT; un marqueur absent avec données locales existantes est UNCLAIMED_LEGACY; un marqueur mal formé est INVALID et bloque le cloud; aucun nom/e-mail/profil ne sert à déduire un propriétaire.
- Tests unitaires purs pour les états valides, UUID invalide, marqueur absent, données vides/non vides et changement A→B.
- Aucun accès SharedPreferences et aucune écriture réseau dans ce modèle.

### Lot B — barrière de synchronisation fail-closed

- Lire l'état propriétaire avant toute préparation de payload ou écriture de sauvegarde/sync.
- Refuser la synchronisation si les données sont legacy non adoptées, guest, invalides ou détenues par un autre UUID.
- Capturer l'UUID et le jeton de session au départ; revalider l'UUID après fetch et avant chaque upload.
- Capturer une révision locale; annuler la fusion si profil actif, propriétaire ou révision ont changé pendant le réseau.
- Tant que le lot C n'est pas livré, le refus doit préserver le mode hors ligne et expliquer comment poursuivre; il ne doit ni effacer ni déplacer les données.

### Lot C — adoption explicite et sauvegarde restaurable

- Écran de confirmation listant le nombre et les noms des profils legacy, avec choix individuel; aucune adoption silencieuse à la connexion.
- Créer une sauvegarde vérifiable avant adoption : version de schéma, propriétaire source, date, IDs de profils, contenu et empreinte.
- Écrire les profils sélectionnés dans l'espace du compte seulement après validation de la sauvegarde et confirmation utilisateur.
- Si l'adoption échoue, revenir à l'état antérieur sans supprimer la copie legacy.

### Lot D — espaces isolés et transitions d'authentification

- Séparer les préférences invitées des préférences propres à chaque UUID, y compris les espaces de routine et de développement.
- Déconnexion : invalider le jeton de génération des syncs, sauvegarder l'espace courant, détacher l'état joueur de l'interface et revenir à l'espace invité; ne rien effacer du cloud.
- Connexion/changement de compte : charger uniquement l'espace dont le propriétaire correspond à l'UUID; aucune fusion avec le précédent espace local.
- Ne pas réutiliser un identifiant de profil entre deux propriétaires; les clés auxiliaires doivent inclure le propriétaire ou être migrées de manière contrôlée.

### Lot E — suppression, restauration et validation intégrée

- Distinguer suppression locale et suppression cloud; les suppressions cloud exigent une tombstone serveur owner-scoped et une politique RLS confirmée.
- Nettoyer les clés auxiliaires après suppression locale validée, en conservant la sauvegarde restaurable.
- Tests d'intégration : A→logout→B, B→logout→A, compte→invité, invité→adoption explicite, UUID absent/mal formé, interruption d'adoption, restauration, profil supprimé non ressuscité, IDs identiques entre comptes, modification pendant sync.
- N'activer l'adoption/suppression cloud qu'après vérification du schéma SQL et des politiques RLS réellement déployées.

### Décision de séquencement

Le prochain changement de code doit être le modèle pur du lot A et ses tests. Le lot B suivra séparément, afin de pouvoir vérifier la politique avant de l'introduire dans le parcours UI. Aucun lot ne doit faire de migration destructive ou lancer automatiquement un transfert de données.


## Lot A — modèle d'appartenance local (2026-12-09)

Ajout de `LocalProfileOwnership.kt` et de ses tests unitaires :

- États explicites : `UnclaimedLegacy`, `Guest`, `Account(userId)` et `Invalid`.
- Une collection existante sans marqueur reste non attribuée ; aucune adoption automatique au login.
- Une collection vide sans marqueur peut démarrer en mode invité.
- Le marqueur de compte est accepté uniquement si son identifiant est un UUID canonique (la casse est normalisée).
- La synchronisation est autorisée par la politique uniquement si l'état est `Account` et que l'UUID de session authentifiée correspond exactement. Les états invité, historique non attribué, invalide ou session absente/malformée sont refusés.
- Les noms, e-mails, identifiants de profil et alliances ne participent jamais à l'identification du propriétaire.

Cette étape est volontairement pure : aucune préférence existante n'est écrite, aucun profil n'est migré, et la politique n'est pas encore branchée au flux réseau. Le branchement et les contrôles de session/revision relèvent du lot B.


## Lot B — verrou de synchronisation (première tranche)

Le bouton de synchronisation vérifie désormais l'état du marqueur `local_game_profiles_owner_v1` avant tout accès cloud. L'envoi est refusé si les profils sont invités, historiques non attribués, invalides, ou si l'UUID du propriétaire ne correspond pas à la session authentifiée.

Pendant une synchronisation autorisée, l'application capture l'UUID de session au départ et le recontrôle avant/après la lecture distante, avant chaque envoi et avant l'application de la fusion locale. Un changement de compte interrompt l'opération au lieu de continuer avec une identité différente.

**Limite volontaire de cette tranche :** aucun parcours ne crée encore ce marqueur de compte. Les installations existantes sans marqueur sont donc bloquées en synchronisation, sans perte ni modification de leurs données locales. L'adoption explicite et la création du marqueur validé appartiennent au lot C ; il faudra les terminer avant de réactiver la synchronisation pour ces profils. Cette protection est fail-closed et privilégie la confidentialité à la disponibilité temporaire du cloud.


## Lot C — décision de sûreté sur la portée de l'adoption (2026-12-09)

La relecture du code avant implémentation a confirmé que les profils et leurs données sont encore stockés dans une seule collection device-global (local_game_profiles_v1) et que le lot B utilise un marqueur propriétaire unique (local_game_profiles_owner_v1) pour cette collection entière. Il n'existe pas encore de propriétaire par profil.

**Conséquence :** afficher une sélection individuelle puis écrire ce marqueur global associerait aussi, à tort, les profils non sélectionnés au compte. Ce serait une régression de cloisonnement. Il ne faut donc pas livrer une adoption partielle avec le modèle actuel.

La voie sûre en deux étapes est :
1. Pour rétablir rapidement un parcours cohérent sans migration complexe, proposer une adoption explicite de toute la collection locale comme un seul ensemble, avec liste et nombre de profils affichés, compte Supabase cible clairement identifié, sauvegarde vérifiée avant tout marqueur, et possibilité d'annuler. Aucun transfert automatique à la connexion.
2. Si l'adoption individuelle est impérative, remplacer d'abord le marqueur global par une table d'appartenance par ID de profil et filtrer toutes les opérations de fusion/téléversement sur cette table. Cela doit inclure les profils distants importés, les profils nouvellement créés et les préférences auxiliaires ; ce changement est une migration distincte et ne doit pas être simulé par une simple sélection UI.

Autre point confirmé : local_game_profiles_backup_v1 est actuellement une simple sérialisation de la liste de profils avec timers, sans enveloppe versionnée, propriétaire, empreinte ni chemin de restauration. Le fait que commit() réussisse ne suffit pas à valider une sauvegarde restaurable. Avant adoption, il faudra écrire une enveloppe versionnée et contrôlée (UUID cible, date, IDs, contenu intégral, empreinte SHA-256), relire le contenu depuis SharedPreferences, recalculer l'empreinte et comparer les IDs avant d'autoriser l'écriture du marqueur. L'ancienne clé de sauvegarde ne doit pas être écrasée avant validation de la nouvelle sauvegarde.

**État de ce passage :** audit de conception uniquement ; aucun profil utilisateur, marqueur, backup ou donnée locale n'est modifié. L'adoption reste bloquée jusqu'à l'interface de confirmation et au mécanisme de sauvegarde/restauration vérifiable.


### Lot C — première tranche : sauvegarde locale vérifiable avant sync (2026-12-09)

Ajout de `LocalProfileBackup.kt` et `LocalProfileBackupTest.kt`.

- Enveloppe sérialisée versionnée (schéma 1), avec date, UUID du compte cible, IDs ordonnés des profils, payload complet et empreinte SHA-256.
- Refus des collections vides, IDs vides ou dupliqués, UUID cible vide, version inconnue, compte cible différent, payload altéré et manifeste incohérent.
- Le flux de synchronisation écrit désormais cette enveloppe dans une nouvelle clé `local_game_profiles_backup_v2`, relit la valeur réellement persistée, vérifie le checksum et les IDs, puis compare les profils restaurés à la collection préparée avant de contacter le cloud.
- L'ancienne clé `local_game_profiles_backup_v1` est laissée intacte ; aucun marqueur de propriétaire n'est créé ou modifié par cette étape.

**Limite restante :** le modèle permet de décoder et vérifier le payload, mais l'application n'a pas encore d'écran utilisateur de restauration ni de parcours de confirmation d'adoption. La synchronisation des profils legacy reste donc bloquée par le lot B. La sauvegarde v2 est une protection préalable à la synchronisation, pas encore une fonctionnalité de restauration exposée à l'utilisateur.

Tests unitaires ajoutés (JUnit 4.13.2 présent dans le projet) pour round-trip, compte incorrect, payload altéré, IDs dupliqués et collection/compte vide. Ils n'ont pas été exécutés dans cette tranche ; aucune compilation, APK ou GitHub Actions n'a été lancé.


## Lot D — audit des transitions connexion / déconnexion (2026-12-09)

Relecture des deux points de déconnexion et du formulaire d'inscription :

- Le bouton de déconnexion dans Réglages et celui de l'écran Compte appellent `auth.signOut()` puis ne mettent à jour que l'état local `session` de leur écran. Ils ne demandent pas au composant racine de détacher l'espace joueur actuellement affiché.
- Les états joueur (alliance, héros, ressources, puissance, analyses et profils locaux) sont chargés au niveau racine depuis les préférences device-globales. Aucune transition observée ne les remplace explicitement par un espace invité lorsque l'UUID change.
- Le formulaire d'inscription peut écrire `alliance_workspace` dans les préférences globales avant de terminer `signUp`. Si l'inscription échoue, ces informations restent dans l'espace global partagé.
- Les préférences auxiliaires `offline_routine_<profileId>` et `development_tracker_<profileId>` sont également indexées par profil, pas par propriétaire de compte.
- Le verrou du lot B empêche une synchronisation avec le mauvais UUID, mais ne suffit pas à empêcher l'affichage local d'un profil précédent après déconnexion/changement de compte.

**Risque confirmé :** sur un appareil partagé, un deuxième compte peut voir les données locales du compte précédent dans l'interface, même si le téléversement cloud est bloqué. La déconnexion ne doit pas effacer ces données ; il faut les mettre en quarantaine dans un espace appartenant à l'ancien UUID, puis afficher un espace invité vide ou propre au nouveau compte.

### Ordre d'implémentation requis pour le lot D

1. Introduire un identifiant d'espace actif explicite (`guest` ou UUID authentifié) et un état de transition central au niveau racine ; les écrans de déconnexion doivent déclencher cette transition, pas seulement modifier leur état `session` local.
2. Sauvegarder atomiquement l'espace courant avant changement, puis charger uniquement les données de l'espace correspondant au nouvel UUID. En cas d'échec de sauvegarde/chargement, rester en mode verrouillé plutôt que montrer les données du précédent compte.
3. Migrer les préférences joueur et auxiliaires vers des clés namespacées par propriétaire, avec migration legacy non destructive et sauvegarde vérifiée.
4. Ne jamais associer le workspace pré-authentification à un UUID automatiquement. Le conserver comme brouillon local invité jusqu'à une confirmation explicite.
5. Ajouter des tests de transitions A→logout→B, A→logout→guest, B→A, échec de login/signup, restauration après redémarrage et session absente/malformée.

**État de ce passage :** audit uniquement ; aucune préférence ni donnée utilisateur n'a été déplacée ou effacée. Ne pas corriger le logout par un simple `session = null` supplémentaire : cela masquerait l'UI d'auth sans isoler les données à la racine.

## Lot D — vérification ciblée du chargement, de la persistance et du sync (2026-12-09)

La relecture ciblée de `LandsOfJailApp.kt` confirme la séquence exacte :

- À la composition de l'écran principal, l'application lit immédiatement `alliance_workspace`, `analyses`, `heroes`, `resources`, `current_power`, `local_game_profiles_v1` et `active_game_profile_v1` depuis `lands_of_jail_account_v1`. Ces états Compose sont initialisés avant toute transition explicite liée à l'UUID de session.
- Le `LaunchedEffect(Unit)` qui restaure le profil actif et pose `accountDataLoaded = true` ne dépend pas de l'identité authentifiée. Les effets suivants réécrivent ensuite les profils et les données joueur dans les mêmes clés globales.
- Le choix d'un autre profil, la création d'un profil et la restauration après sync modifient ces mêmes états globaux ; aucune clé de propriétaire n'est utilisée pour charger l'espace joueur affiché.
- Le verrou de sync vérifie bien le marqueur global et revalide l'UUID de session pendant les appels réseau. En revanche, il ne capture pas de révision locale immuable : les données sont préparées depuis les états Compose, puis la fusion distante peut remplacer `localProfiles` après un délai réseau. Une édition locale intervenue entre-temps peut donc être perdue ou écrasée.
- Les deux boutons de déconnexion (Réglages et Compte) appellent `auth.signOut()`, puis mettent uniquement à jour l'état `session` de leur écran. Ils ne demandent pas au composable racine de sauvegarder/détacher l'espace joueur ou de revenir à un espace invité.
- Le formulaire d'inscription écrit `alliance_workspace` dans les préférences avant l'appel à `signUp`. Si l'inscription échoue, les valeurs saisies restent dans l'espace global partagé.
- Les préférences auxiliaires `offline_routine_<profileId>` restent elles aussi non cloisonnées par UUID. Le tracker de développement doit être traité avec le même principe lors de l'inventaire des stores secondaires.

### Décision de mise en œuvre après vérification

Ne pas ajouter simplement un `activeWorkspaceId` Compose ni changer les noms de clés dans ce composable de grande taille : tant que les effets de persistance, les écrans de connexion, les captures, les préférences auxiliaires et la sync n'utilisent pas tous la même frontière de propriétaire, une bascule visuelle ne constituerait pas une isolation réelle.

La tranche suivante doit d'abord extraire un contrôleur de transition testable (session précédente/nouvelle, propriétaire local, génération de sync), puis le brancher à un point racine unique. La migration des données doit rester séparée et non destructive : sauvegarder/vérifier, charger l'espace invité ou celui du UUID exact, puis seulement activer les écritures. Tant que ce branchement complet n'est pas prêt, les profils historiques non attribués restent en local et la sync reste bloquée.

Aucun profil, marqueur, fichier de préférences, compte ou donnée cloud n'a été déplacé ou modifié pendant cet audit ciblé. Aucun test Gradle, build APK ou workflow Actions n'a été lancé.

## Lot D — inventaire complémentaire des préférences auxiliaires (2026-12-09)

L'inventaire des accès SharedPreferences dans l'écran Ressources précise le périmètre de migration :

- Les minuteries sont lues/écrites dans un fichier distinct `offline_routine_<profileId>`. Le nom dépend uniquement de l'identifiant local du profil, pas du UUID Supabase.
- Une migration historique copie le contenu de `offline_routine` vers le profil courant lorsque `migrateLegacyRoutine` est vrai, puis pose un indicateur global `offline_routine_profile_migration_v1/done`. Elle ne vérifie ni le propriétaire du profil, ni l'identité de session. Il ne faut donc pas réexécuter cette migration automatiquement pour chaque compte.
- Les objectifs Forticlad, équipement, noyaux, hyperalliage et satellites sont stockés dans `development_tracker_<profileId>`, également sans namespace de propriétaire.
- La suppression d'un profil doit donc traiter ses deux espaces auxiliaires après sauvegarde vérifiée ; nettoyer uniquement `local_game_profiles_v1` laisserait des données orphelines susceptibles d'être relues si le même ID réapparaît.
- Les caches de codes cadeaux et de veille de jeu sont aussi locaux, mais ne constituent pas le même type de données personnelles de joueur ; ils ne doivent pas être déplacés aveuglément avec les profils.

Conséquence pour la migration : créer un inventaire explicite des stores à transférer par profil, distinguer les stores globaux fonctionnels des données de joueur, inclure routines et suivi de développement dans le backup vérifié, et ne marquer la migration comme terminée qu'après relecture de chaque destination. Le drapeau de migration historique ne peut pas servir de preuve d'isolation par compte.

Aucun store auxiliaire n'a été déplacé, supprimé ou renommé dans cette vérification.

## Lot E — contrôleur pur de transition et invalidation des syncs (2026-12-09)

Ajout d'un premier composant Kotlin indépendant de Compose et des préférences :

- `WorkspaceTransitionState` gère le propriétaire courant, une génération monotone, l'état de transition et la cible en attente.
- `begin(target)` masque immédiatement le propriétaire précédent et produit un jeton de transition.
- `complete(token)` n'accepte que le jeton de la dernière transition ; une réponse asynchrone ancienne ne peut donc pas réactiver un compte précédent.
- `fail(token)` garde l'espace verrouillé et ne révèle pas les données précédentes.
- Les leases de sync sont émises uniquement pour un compte avec UUID valide ; invité, héritage non attribué et propriétaire invalide ne peuvent pas obtenir de lease.
- `accepts(lease)` permet au point d'appel réseau de rejeter une réponse si la génération ou le propriétaire a changé depuis le départ de l'opération.
- Les UUID de compte sont normalisés/validés avant activation.

Tests unitaires ajoutés (non exécutés) : bascule A→B, déconnexion vers invité, rejet d'une complétion obsolète, échec verrouillé, invalidation d'une sync précédente, validation du propriétaire et de la génération, absence de lease cloud invité et rejet d'UUID malformé / de données héritées non attribuées.

**Limite importante :** ce contrôleur est ajouté mais n'est pas encore branché au composable racine ni aux écritures SharedPreferences. Il ne prétend donc pas isoler déjà les données à l'exécution. La prochaine tranche doit l'intégrer à un seul point racine, puis migrer les stores en transaction non destructive. Aucun test Gradle, build APK ou workflow Actions n'a été lancé.

## Lot F — convention de stockage cloisonné (2026-12-09)

Ajout de `WorkspaceStorageNamespace`, une politique pure et déterministe de noms d'espaces de stockage :

- Chaque propriétaire validé reçoit un fichier de préférences distinct : invité ou UUID Supabase canonique.
- Les clés de données joueur autorisées sont explicitement limitées à alliance, analyses, héros, ressources, puissance, collection de profils et profil actif. Les clés inconnues sont rejetées.
- Les préférences auxiliaires minuteries et suivi de développement ont des fichiers distincts par propriétaire, profil et type de store. L'identifiant de profil est encodé en hexadécimal UTF-8 pour éviter collisions de séparateurs et chemins.
- Les données `UnclaimedLegacy`, les propriétaires invalides et les UUID malformés ne peuvent pas recevoir de namespace.
- Les codes cadeaux et caches de veille ne sont pas inclus dans la liste des données joueur à migrer.

Tests ajoutés (non exécutés) : séparation compte A/compte B/invité, stabilité après normalisation UUID, distinction des stores auxiliaires, encodage collision-safe des ID, rejet des propriétaires hérités/invalides, des clés inconnues et des ID invalides.

**Limite :** cette étape définit la destination et les règles, mais ne copie aucune donnée et n'a pas encore remplacé les accès directs à `lands_of_jail_account_v1`. Il faut encore un migrateur transactionnel qui copie les types SharedPreferences, relit chaque valeur et ne valide la bascule qu'après vérification complète ; les anciennes clés doivent rester intactes jusqu'à confirmation. Aucun test Gradle, build APK ou workflow Actions n'a été lancé.

## Lot G — plan de migration transactionnelle, 10 garde-fous (2026-12-09)

Ajout de `WorkspaceMigrationPolicy` et de son modèle de snapshot typé. La migration n'est toujours pas branchée à Android : cette couche produit uniquement un plan vérifiable, sans écrire ni effacer de préférence.

Les dix garde-fous couverts :

1. **Types préservés** : String, Int, Long, Float, Boolean et StringSet sont représentés sans conversion en texte.
2. **Liste blanche** : seules les clés joueur autorisées sont proposées ; les caches fonctionnels (ex. codes cadeaux) sont signalés comme ignorés.
3. **Empreinte stable** : SHA-256 déterministe, indépendant de l'ordre des clés et de l'ordre d'un StringSet.
4. **Encodage non ambigu** : longueur des chaînes et marqueurs de type empêchent les collisions liées aux séparateurs ou retours à la ligne.
5. **Autorisation liée au propriétaire** : l'autorisation doit désigner le même propriétaire cible, avec UUID canonique.
6. **Autorisation liée au snapshot** : toute modification des données ou du marqueur invalide l'empreinte approuvée.
7. **Sauvegarde vérifiée obligatoire** : aucun plan n'est produit si la sauvegarde complète n'est pas déclarée vérifiée.
8. **Adoption héritée explicite** : une collection non attribuée exige une confirmation explicite ; les données appartenant à un autre compte sont bloquées.
9. **Destination sans écrasement** : toute clé cible déjà présente bloque l'ensemble du plan ; aucun mélange partiel.
10. **Source conservée** : le plan impose `preserveLegacySource=true` ; suppression et bascule ne sont pas autorisées à ce stade.

Tests ajoutés/complétés : 22 cas dans `WorkspaceMigrationPolicyTest` (non exécutés). Ils couvrent aussi invité, compte différent, marqueur invalide, snapshot vide/cache seul, UUID majuscule, collisions d'empreinte et types différents.

**Prochaine étape technique :** implémenter l'exécuteur Android sur SharedPreferences, lire chaque valeur via son type réel, écrire les valeurs dans un fichier de destination temporaire, relire et comparer toutes les valeurs, puis publier un marqueur de migration atomique. Tant que ce protocole n'est pas en place, les anciennes préférences restent la seule source active et aucun écran ne propose d'adoption.


## Lot H — conservation et relance des captures en erreur (2026-12-09)

Revue complémentaire de la file OCR dans `LandsOfJailApp.kt` après la sauvegarde synchrone des résultats :

- Le bouton de fermeture supprimait auparavant les fichiers de toutes les entrées, y compris celles en erreur dont l'image est précisément la source nécessaire à une relance.
- Il ne retire désormais que les entrées terminées et leurs fichiers ; les entrées en erreur restent dans la file et leurs images sont conservées.
- Une action « Réessayer les erreurs » remet les tâches en attente et réarme le worker avec une nouvelle génération.
- Le compteur/avertissement indique les erreurs persistantes au lieu de présenter la file comme entièrement terminée.

Commit code : `b9b6be9`. Aucun test Gradle, build APK ou workflow Actions n'a été lancé. La file n'est pas encore considérée comme entièrement validée : il reste à vérifier le traitement des chemins manquants/corrompus à la restauration et les échecs de sauvegarde du snapshot de file.


### Lot H — restauration défensive des entrées de file (complément)

- À la reprise, une entrée dont le fichier a disparu ou est vide n'est plus silencieusement éliminée : elle devient une entrée `missing` visible, qui ne sera pas envoyée au worker OCR.
- Les chemins restaurés sont acceptés uniquement si leur parent canonique est le dossier privé `queued_captures`. Une valeur de préférence ne peut donc pas faire traiter ou supprimer un fichier arbitraire hors de ce dossier.
- Les références manquantes sont conservées dans le snapshot jusqu'à ce que l'utilisateur les efface explicitement ; les tâches réellement présentes restent relançables.

Commit complémentaire : `2bd905c`. Limite restante : un JSON de file entièrement illisible passe encore par le fallback vide ; ce cas doit être traité séparément pour garantir la conservation du snapshot corrompu. Aucun test/build/Actions exécuté.


### Lot H — snapshot JSON illisible (complément)

- Un snapshot `pending` qui ne peut pas être décodé n'est plus remplacé automatiquement par une file vide : l'écriture automatique est suspendue et l'écran affiche un avertissement.
- La réinitialisation proposée archive d'abord le contenu brut dans `pending_corrupt_backup` avec validation synchrone ; le snapshot actif n'est remplacé par `[]` qu'après réussite de cette sauvegarde.
- Si l'archivage ou la réinitialisation échoue, l'ancien contenu reste conservé et un message d'erreur est affiché.

Commits complémentaires : `c6af32d`, `683c33a`. Cette sauvegarde est locale aux préférences de l'application ; elle n'est pas une exportation externe. Aucun test/build/Actions exécuté.


### Lot H — ordre durable avant suppression du fichier source

Après la sauvegarde de l'analyse et de ses données dérivées, le worker prépare maintenant le snapshot de file sans l'élément terminé et le valide par `commit()` sur le thread IO. Le fichier image n'est supprimé qu'après réussite des deux écritures durables (résultat + snapshot de file). Si l'une échoue, l'image et l'identifiant stable restent disponibles et l'entrée passe en erreur relançable. Cela évite de laisser un ancien snapshot pointer vers une image déjà supprimée lorsque la mise à jour de la file échoue.

Commit : `b54c49f`. Aucun test/build/Actions exécuté.


### Lot H — écritures durables hors du thread UI

La sérialisation des données d'analyse est préparée sur le thread UI, mais les appels SharedPreferences `commit()` du résultat et du snapshot de file sont exécutés sur `Dispatchers.IO`. Le worker attend leur résultat avant toute suppression de l'image source ; l'interface n'est donc pas bloquée par ces écritures synchrones.

Commit : `98e0a75`. Aucun test/build/Actions exécuté.


### Lot H — échec de sauvegarde automatique du snapshot et protection du snapshot corrompu

- L'effet Compose qui persiste les changements d'état de la file vérifie maintenant le résultat de `commit()` et expose un avertissement visible si l'écriture échoue, y compris lorsque la file est vide.
- L'ajout de captures est bloqué tant qu'un snapshot illisible n'a pas été archivé/réinitialisé explicitement ; une nouvelle sélection ne peut donc plus écraser accidentellement le contenu brut à récupérer.

Commits : `3c33ea3`, `d455223`. Aucun test/build/Actions exécuté.


### Lot H — ajout malgré références manquantes et copie partielle

- Les entrées `missing` restent dans le snapshot et visibles, mais leur absence de fichier ne bloque plus l'ajout de nouvelles captures valides. Les autres entrées doivent toujours avoir un fichier non vide.
- Si une sélection contient des images impossibles à copier, les captures copiées avec succès peuvent être ajoutées, et le nombre d'échecs partiels est signalé à l'utilisateur. Si aucune copie ne réussit, un message d'erreur est affiché.

Commit : `b91d07e`. Aucun test/build/Actions exécuté.


Complément de présentation : l'avertissement de copie partielle est transmis via le snackbar après ajout des captures valides, afin qu'il ne soit pas effacé immédiatement par le démarrage du worker.


### Lot H — persistance complète du profil après OCR (2026-12-09)

Revue du modèle de données après la protection de la file : `mergeNewAnalysis()` fusionne aussi les robots. Or ces données sont enregistrées dans `LocalGameProfileSnapshot` et pas dans les quatre clés SharedPreferences historiques (analyses, héros, ressources, puissance) écrites par le worker. Le profil actif complet est maintenant sauvegardé synchroniquement avec les résultats OCR, après vérification que le chargement du compte est terminé et qu'un profil actif existe. Cela inclut les robots et les autres champs du snapshot. Si le profil n'est pas prêt ou si le commit échoue, l'image source reste conservée et l'analyse n'est pas marquée terminée.

Commit : `1718ab0`. Aucun test/build/Actions exécuté.


### Lot H — libellé fidèle de l'état de la file

Le bandeau ne présente plus systématiquement une file arrêtée comme « terminée ». Il distingue maintenant la récupération d'un snapshot corrompu, un échec d'enregistrement, les tâches en erreur, les références manquantes et la fin normale. Le pourcentage reste un indicateur de progression, tandis que le texte explicite le blocage éventuel.

Commits : `c08d5ae`, `430a288`. Aucun test/build/Actions exécuté.


### Lot H — conservation des archives de file corrompue

La récupération d'un snapshot illisible n'écrase plus l'archive précédente. Chaque nouvelle sauvegarde utilise la première clé libre parmi `pending_corrupt_backup`, puis `pending_corrupt_backup_1`, etc. La file active n'est réinitialisée qu'après réussite du commit de l'archive choisie.

Commit : `992a98e`. Aucun test/build/Actions exécuté.


### Lot H — nettoyage des copies interrompues à l'import (2026-12-09)

L'audit du chemin d'import a révélé qu'une annulation de l'activité pendant la copie de plusieurs captures pouvait laisser sur disque les fichiers déjà copiés mais pas encore référencés dans le snapshot durable. Ces fichiers orphelins n'étaient pas visibles dans la file et pouvaient occuper inutilement le stockage privé.

- Chaque copie réussie est désormais suivie immédiatement.
- Si l'import est annulé ou si la validation/l'écriture du snapshot échoue avant son commit, les nouvelles copies seulement sont supprimées, y compris pendant une annulation de coroutine grâce à un nettoyage non annulable sur le dispatcher IO.
- Dès que le snapshot complet est validé et commité, les fichiers sont conservés et exposés à la file ; un arrêt ultérieur ne déclenche donc pas leur suppression.
- La cohérence du nombre d'entrées JSON est vérifiée avant l'écriture du snapshot, et non après.

Commits : `747d6ef`, `2f32a50`. Aucun test Gradle, build APK ou workflow Actions n'a été lancé. Le correctif reste à valider par tests et sur appareil.


## Lot H — audit complémentaire de concurrence des instantanés (2026-12-09)

Relecture croisée des trois chemins d'écriture de `capture_queue_v1/pending` dans `ui/LandsOfJailApp.kt` :

- l'effet Compose de persistance automatique écrit l'instantané des tâches non terminées après les changements de statut de la file ;
- l'ajout de captures écrit directement un instantané durable avant de publier les nouvelles tâches au worker ;
- le worker écrit directement un instantané sans l'élément terminé avant de supprimer son fichier source.

Ces chemins utilisent tous `SharedPreferences.commit()`, mais aucun verrou ou mécanisme de révision commun ne sérialise les écritures. L'effet Compose effectue aussi son commit dans une coroutine IO qui peut avoir été lancée avant qu'un chemin direct du worker n'écrive son propre instantané. Le code actuel conserve donc un risque de dernière écriture obsolète : une ancienne photographie de la file pourrait réintroduire au redémarrage une référence vers une capture déjà traitée/supprimée, ou faire réapparaître un élément déjà retiré.

La conséquence attendue est surtout une référence manquante ou une réanalyse idempotente (l'ID d'analyse est stable), mais cela reste une incohérence de persistance à corriger. Il ne faut pas masquer ce cas en supprimant automatiquement les références restaurées : elles doivent rester visibles et récupérables comme les entrées manquantes déjà gérées.

**Décision :** ne pas ajouter un simple mutex local autour d'un instantané déjà calculé ; cela sérialiserait les commits sans garantir que le contenu écrit est le plus récent. La correction doit centraliser la production et l'écriture des instantanés avec une révision monotone (ou un writer unique recevant l'état courant au moment du commit), puis tester les interleavings ajout ↔ fin d'analyse ↔ retrait ↔ restauration. Aucun comportement ni fichier utilisateur n'a été modifié pendant cet audit. Aucun test Gradle, build, APK ou workflow Actions n'a été lancé.
