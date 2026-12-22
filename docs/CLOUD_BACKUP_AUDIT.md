# Audit sauvegardes cloud et transfert téléphone–tablette

Date : 14/12/2026  
Branche examinée : `android/rebuild-from-main`  
Périmètre : `SupabaseAuthRepository.kt`, `CloudPlayerProfileBackupCard.kt`, `CloudGameAccountProfilePayload.kt`, `CloudProfilePayloadValidator.kt`, `PlayerProfileBackupArchive.kt`.

## Résultat vérifié

### 1. Synchronisation légère d'un profil cloud
- **CODE PRÉSENT** — `syncGameAccountProfile()` sérialise un seul `CloudGameAccountProfilePayload` dans `game_account_profiles`.
- **CODE PRÉSENT** — limite UTF-8 de 750 000 octets contrôlée avant parsing/envoi et de nouveau avant restauration depuis la carte cloud.
- **CODE PRÉSENT** — le payload versionné transporte `SavedPlayerProfile` et une progression facultative ; les anciennes lignes au format direct restent lisibles.
- **LIMITE CONFIRMÉE** — restauration d'un profil isolé efface les URI d'images d'analyses (`imageUriString = ""`). L'interface annonce explicitement que les images de captures ne sont pas incluses. Ce mécanisme n'est donc pas une sauvegarde complète.

### 2. Archive ZIP cloud complète
- **CODE PRÉSENT** — archive immuable dans le bucket privé `player-profile-backups`, chemin préfixé par l'UUID du compte et suffixé par UUID + SHA-256.
- **CODE PRÉSENT** — taille autorisée de 1 octet à 160 Mio ; export ZIP stocké dans `noBackupFilesDir`.
- **CODE PRÉSENT** — TUS reprenable par blocs de 6 Mio ; position confirmée côté serveur ; reprises après interruption et contrôle du fichier local par taille + SHA-256.
- **CODE PRÉSENT** — état de reprise chiffré AES/GCM, clé conservée via Android Keystore ; lié à l'identifiant du compte.
- **CODE PRÉSENT** — redirections HTTP désactivées pour TUS ; URL de reprise validée en HTTPS sur l'hôte Storage attendu.
- **CODE PRÉSENT** — listing limité au préfixe du compte connecté ; téléchargement authentifié, limite 160 Mio et vérification SHA-256 avant restitution du fichier.
- **CODE PRÉSENT** — l'interface demande confirmation avant restauration ZIP et indique que profils, routines et progression de la tablette seront remplacés ; les données du téléphone source ne sont pas modifiées.
- **CODE PRÉSENT** — le ZIP local est ensuite remis au restaurateur d'archive existant, qui conserve ses contrôles d'intégrité et son rollback.

### 3. Écarts et risques encore ouverts
- **CORRIGÉ — commits `2dda8fb` et `b08f4b1`** — le téléchargement compare désormais le `Content-Length` connu à `CloudProfileArchiveInfo.sizeBytes`, compte les octets réellement lus, impose l'égalité exacte à la fin et supprime le fichier partiel en cas d'erreur. Ce point n'est plus ouvert ; tests automatisés toujours réservés au lot K.
- **À FAIRE** — le parcours cloud de restauration complète doit être testé avec une archive réelle, un compte de test et des données préexistantes sur la tablette ; aucun test appareil n'est revendiqué.
- **À FAIRE** — comparer explicitement les catégories ZIP (profils, profil actif, progression, routines, plannings, images, captures, métadonnées) avec le besoin de transfert et vérifier le comportement de restauration pour chacune.
- **CORRIGÉ — lots 50 et 404** — images exportées/importées par staging disque et SHA-256 en flux ; les octets d'image ne sont plus conservés intégralement en mémoire. Les tests de stockage limité et les essais appareil restent à faire.
- **À FAIRE** — documenter et tester les conflits multi-appareils et la sélection de l'archive à restaurer ; le ZIP est une restauration complète avec remplacement confirmé, pas une fusion automatique.
- **À FAIRE** — vérifier la conservation du ZIP local après upload réussi et la politique de nettoyage des fichiers temporaires dans tous les chemins d'erreur/reprise.
- **NON EXÉCUTÉ** — aucun test, build, workflow GitHub Actions, transfert réel téléphone→tablette ou restauration réelle n'a été lancé pendant cet audit.

## Décisions
- **GARDER** la synchronisation légère pour restaurer un profil sans images et préserver les autres profils locaux.
- **GARDER** le ZIP cloud comme voie de transfert complet, sous réserve de tests réels et de la réduction du pic mémoire.
- **NE PAS** présenter les deux voies comme équivalentes : l'une est une restauration ciblée de profil, l'autre remplace les données couvertes par l'archive après confirmation.
- **PROTÉGER** le téléphone source : aucune désinstallation, purge, suppression de sauvegarde ou suppression de données n'est autorisée par cet audit.

### 4. Contrôle du parcours d'interface et des reprises
- **CODE PRÉSENT** — la sauvegarde légère prend un snapshot durable sous `BackupStorageCoordinator`, contrôle l'identité/ownership de chaque profil et vérifie profil + progression avant le premier envoi.
- **CODE PRÉSENT** — l'envoi léger multi-profils est séquentiel et non transactionnel ; en cas d'échec après plusieurs profils, l'interface indique le nombre déjà synchronisé et propose une reprise idempotente par les mêmes identifiants. Il ne faut donc pas le présenter comme un commit atomique.
- **CODE PRÉSENT** — le bouton ZIP reprend d'abord un transfert TUS en attente ; sinon il exporte un ZIP dans le stockage privé durable. Après upload réussi, l'interface supprime le ZIP local temporaire ; en cas d'échec, il le conserve pour permettre la reprise.
- **CODE PRÉSENT** — si l'upload est terminé mais que la lecture de l'historique cloud échoue, l'interface conserve le succès et affiche l'archive renvoyée par l'upload.
- **À TESTER** — confirmer ces chemins de succès, échec partiel, interruption réseau et reprise après fermeture forcée du processus sur appareils réels.

### 5. Correctif de cohérence de taille du téléchargement cloud
- **CORRIGÉ — commit `2dda8fb`, puis ajustement `b08f4b1`** — avant téléchargement, la taille annoncée par les métadonnées doit être comprise entre 1 octet et 160 Mio.
- **CORRIGÉ** — si HTTP fournit un Content-Length connu, il doit correspondre à la taille annoncée ; si HTTP ne le fournit pas (`-1`), le téléchargement reste autorisé mais le comptage réel est obligatoire.
- **CORRIGÉ** — pendant le streaming, le nombre d'octets ne peut dépasser ni 160 Mio ni la taille annoncée ; à la fin, le nombre réel doit être exactement égal à la taille annoncée, puis le SHA-256 est vérifié.
- **SÉCURITÉ** — toute erreur de taille ou de hash supprime le fichier destination partiel ; le restaurateur n'est pas appelé avec ce fichier.
- **NON EXÉCUTÉ** — aucun test automatisé ni build n'a été lancé ; le correctif doit être validé par les tests du lot K.


## Lot 50 — rectification après refactorisation du ZIP (14/12/2026)

La description historique ci-dessous, qui signalait des images et entrées ZIP conservées en `ByteArray`, n'est plus à jour. La branche actuelle contient le staging disque.

### État actuel vérifié dans le code
- **CORRIGÉ** — export des images en flux vers des fichiers privés temporaires ; taille par image bornée et SHA-256 calculé en flux. Les correspondances URI→fichier/digest restent en mémoire, pas les octets complets des images.
- **CORRIGÉ** — import des entrées image ZIP en flux vers des fichiers temporaires privés ; limites par entrée et globales appliquées pendant la copie ; empreintes calculées en flux.
- **CORRIGÉ** — `StagedArchiveEntries` garde les métadonnées JSON en mémoire et les images sous forme de références de fichiers `StagedArchiveImage`.
- **CORRIGÉ** — le staging est nettoyé dans le chemin de fin d'import ; les images ne sont publiées qu'après validation des références et empreintes.
- **GARANTIES À PRÉSERVER** — validation du conteneur ZIP, comparaison des entrées locales/centrales, rejet des chemins dangereux et doublons, limites, SHA-256, validation métier avant commit des préférences, fsync/rename et rollback.

### Vérifications qui restent nécessaires
1. Tests Robolectric du staging, du disque plein, des erreurs d'écriture, de l'annulation, des empreintes erronées et du rollback.
2. Essai sur appareil avec une archive proche des limites de taille et un stockage presque plein.
3. Vérifier après arrêt forcé que les temporaires abandonnés sont nettoyés sans toucher aux images référencées.

### Statut
- **CODE PRÉSENT** — staging disque et hash en flux repérés dans `PlayerProfileBackupArchive.kt`.
- **TESTS ÉCRITS** — plusieurs tests de staging/rollback sont présents dans `PlayerProfileBackupArchiveTest.kt`, mais leur exécution reste réservée au lot K.
- **NON EXÉCUTÉ** — aucun test, build, APK, workflow Actions ou transfert appareil dans cette passe.
- **Décision** — conserver les contrôles d'intégrité et les limites ; ne pas revenir à une accumulation des images décompressées en mémoire.

## Lot 51 — validation du payload cloud par profil (14/12/2026)

- **AUDITÉ** `CloudPlayerProfileBackupCard` : avant envoi, snapshot pris sous `BackupStorageCoordinator`; chaque profil doit avoir un ID valide et unique, un nom de 1 à 32 caractères et un ownership explicitement rattaché au compte. Le validateur borne collections et progression, puis l'enveloppe JSON est plafonnée à 750 000 octets avant le premier envoi.
- **AUDITÉ** Restauration : JSON distant plafonné à 750 000 octets avant décodage ; `profileId` et `profileName` contrôlés ; validateur profil/progression appelé ; ID interne comparé à l'ID de ligne cloud et `progressionProfile.profileId` doit correspondre au profil. Les URI d'images sont effacées et les routines partagées sont explicitement exclues de ce chemin ciblé.
- **CONFIRMÉ** `CloudGameAccountProfilePayload` exige la version 1 et vérifie l'égalité des identifiants profil/progression. `decodeCloudGameAccountProfilePayload()` ne traite un objet portant un marqueur d'enveloppe (`version`, `playerProfile` ou `progressionProfile`) que comme enveloppe ; un marqueur mal formé ou une version future ne doit pas être interprété comme un ancien profil brut.
- **FAIT** Ajout de deux tests de non-régression dans `CloudGameAccountProfilePayloadTest.kt` : version 2 rejetée ; marqueur d'enveloppe mal formé non rétrogradé en profil historique.
- **NON EXÉCUTÉ** Tests non lancés, aucun build/APK/Actions. Aucun code de production, donnée joueur, compte, sauvegarde ou secret modifié/supprimé.
- **Limite restante** : ces tests verrouillent un comportement déjà présent ; ils ne prouvent pas encore l'intégralité des champs de tous les modèles ni la restauration réelle. Les tests restent réservés au lot K.


## Lot 409 — inventaire réel des données transportées par le ZIP (14/12/2026)

### Couverture confirmée dans le code et les tests existants

- **PROFILS** — tous les profils enregistrés, pas seulement le profil actif ; l'identifiant actif est transporté séparément et doit correspondre à un profil présent.
- **DONNÉES DE JEU** — analyses terminées, héros, robots, ressources, puissance, niveau et bâtiments Forticlad, progression du laboratoire, historique Gorilla et événements.
- **ALLIANCE** — le modèle `SavedPlayerProfile` contient `allianceWorkspace` et `cloudAllianceId` ; ces champs sont donc sérialisés avec chaque profil. Le test de transfert vérifie serveur 311, alliance YRo, rang R5 et membre.
- **COACH** — migration des données Coach de chaque profil avant le snapshot ; les clés `progression_profile_<id>` et leurs marqueurs de migration sont incluses dans les préférences de progression.
- **SVS / OBJECTIFS** — objectifs de puissance, troupes et ressources ainsi que les cinq cases de préparation SvS.
- **ROUTINES** — `routine_items_v1` et l'ancien magasin `offline_routine` ; un snapshot vide signifie bien une liste vide à restaurer, et non la conservation de l'ancien planning tablette.
- **CAPTURES** — les images référencées par les analyses terminées sont ajoutées au ZIP, dédupliquées par SHA-256 ; leurs références sont réécrites vers les entrées de l'archive puis restaurées vers des fichiers privés vérifiés.
- **JOURNAL GORILLA** — le journal global est exporté ; si celui-ci est vide, le journal du profil actif sert de repli.

Les tests présents dans `PlayerProfileBackupArchiveTest.kt` vérifient notamment le transfert de héros, robots, ressources, Forticlad, Alliance, SvS, identifiants cloud, routines, objectifs et Coach multi-profils. Ils sont écrits mais **pas encore exécutés** (lot K).

### Exclusions intentionnelles / limites à ne pas masquer

- Les secrets, jetons, sessions et identifiants d'authentification ne sont pas exportés.
- Les préférences locales sans rapport avec les données joueur ne sont pas remplacées.
- La file d'analyses en attente (`pending_background_analyses`) et les analyses historiques hors du modèle de profils ne sont pas transportées comme tâches en cours ; seules les analyses déjà enregistrées dans les profils et leurs images accessibles sont couvertes.
- Les temporaires de capture et fichiers de cache non référencés ne sont pas des données de sauvegarde.
- Le ZIP restaure l'ensemble des données couvertes et remplace l'état correspondant sur la tablette ; il ne fusionne pas automatiquement les deux appareils.

### Conclusion du lot 409

- **COUVERTURE DU MODÈLE CONFIRMÉE** — aucune omission du modèle `SavedPlayerProfile` n'a été trouvée dans le chemin ZIP inspecté.
- **COUVERTURE DES PRÉFÉRENCES CONFIRMÉE** — Coach, objectifs, SvS, routines et données historiques supportées ont un chemin d'export/import explicite.
- **À VALIDER ENCORE** — exécution des tests, essai réel téléphone→tablette, stockage faible, arrêt forcé et réseau interrompu.
- **NON EXÉCUTÉ** — aucun test, build, workflow Actions, APK ou transfert réel lancé pendant ce lot.


## Lot 410 — frontières transactionnelles de l'import ZIP (14/12/2026)

### Séquence vérifiée

1. **Sérialisation** — l'import prend le verrou exclusif `BackupStorageCoordinator` et invalide les autosauvegardes en attente avant lecture ; une seconde invalidation intervient avant de libérer le verrou.
2. **Validation préalable** — le ZIP complet est copié dans un fichier temporaire privé sous limite physique ; son répertoire central est vérifié ; les entrées locales et centrales doivent correspondre ; noms, doublons, limites, manifeste, SHA-256, profils, routines et références d'images sont contrôlés avant remplacement des préférences.
3. **Images** — les images sont d'abord extraites en staging privé ; chaque image restaurée est écrite dans un fichier temporaire, synchronisée avec `fsync`, re-hachée puis publiée par renommage. Une image préexistante n'est réutilisée qu'après contrôle de sa taille et de son SHA-256.
4. **Commit des données** — un snapshot des préférences précédentes est pris ; les profils, profil actif, journal Gorilla, routines, Coach, objectifs/SvS et marqueurs d'identité cloud sont appliqués par un seul `SharedPreferences.Editor.commit()`.
5. **Échec du commit** — le code tente de restaurer les anciennes valeurs. Si ce rollback réussit, les nouvelles images créées pendant cette tentative sont supprimées. Si le rollback échoue, les images sont conservées pour éviter de casser un profil dont l'état durable est incertain.
6. **Fin / reprise après arrêt** — le staging ZIP et les images temporaires d'extraction sont nettoyés dans les blocs `finally`. Le nettoyage au démarrage ne supprime que les fichiers générés reconnus et les images SHA-256 non référencées ; il s'arrête sans suppression si les profils ou une URI locale sont illisibles.

### Couverture des tests présents

- **TESTS ÉCRITS** — ZIP tronqué, répertoire central incohérent, entrées dupliquées, traversal, archive altérée, profil/routine invalide et référence d'image absente : l'ancien état tablette doit rester intact.
- **TESTS ÉCRITS** — erreur tardive après restauration d'image : suppression des nouvelles images et conservation des images vérifiées préexistantes.
- **TESTS ÉCRITS** — nettoyage des ZIP temporaires rejetés, nettoyage des images orphelines et arrêt du nettoyage sur données de profil illisibles ou URI locale malformée.
- **TESTS ÉCRITS** — restauration des types inattendus des marqueurs de rollback.
- **NON COUVERT PAR UN ESSAI RÉEL** — panne électrique/arrêt du processus à chaque frontière, stockage réellement plein, erreur matérielle de `fsync`/rename et échec forcé de `commit()` puis du rollback.

### Conclusion du lot 410

- **CODE PRÉSENT** — ordre validation → staging image durable → commit des préférences → nettoyage/rollback.
- **RISQUE RÉSIDUEL** — la sûreté après arrêt brutal repose aussi sur le nettoyage au prochain démarrage ; elle n'est pas prouvée par un essai sur tablette.
- **À FAIRE** — ajouter/compléter les scénarios d'injection de panne si le harnais le permet, puis exécuter toute la suite au lot K et réaliser les essais appareil.
- **NON EXÉCUTÉ** — aucun test, build, workflow Actions, APK ou transfert réel lancé pendant ce lot.


## Lot 411 — pagination et choix d'une archive cloud (14/12/2026)

### Défaut corrigé

- **DÉFAUT** — la pagination Storage utilisait le nombre d'archives conservées après filtrage client comme taille de page et comme incrément d'offset. Si une page serveur contenait des entrées non reconnues, la lecture pouvait s'arrêter trop tôt ou reprendre au mauvais offset.
- **CORRIGÉ — commits `73b6621` et `4bc4275`** — la taille brute du tableau reçu est désormais conservée séparément du nombre d'archives valides ; l'offset avance du nombre brut de lignes et la fin de pagination dépend de la taille brute de la page.
- **TESTS ÉCRITS** — page complète malgré filtrage, page finale courte, incrément depuis un offset non nul et rejet d'une taille négative dans `CloudArchivePaginationTest.kt`.

### Comportement de sélection vérifié

- **CODE PRÉSENT** — les archives sont listées sous le préfixe du compte connecté et triées par `created_at` décroissant ; chaque archive est immuable et son nom inclut UUID + SHA-256.
- **CODE PRÉSENT** — l'écran présente date, nom technique et taille ; l'utilisateur choisit explicitement l'archive et confirme avant le remplacement des données de la tablette.
- **LIMITE D'ERGONOMIE** — la liste ne présente pas le nom de l'appareil source, le profil actif ni un résumé des profils contenus. Pour choisir entre plusieurs sauvegardes proches, il faut donc se baser principalement sur la date, la taille et l'identifiant de fichier.
- **PROTECTION** — aucune suppression d'archive cloud n'est proposée par cet écran ; la restauration ne modifie pas le téléphone source.

### Conclusion du lot 411

- **CODE CORRIGÉ** — offset de pagination calculé sur les lignes brutes du serveur.
- **TESTS ÉCRITS / NON EXÉCUTÉS** — validation automatique réservée au lot K.
- **AMÉLIORATION NON BLOQUANTE** — ajouter plus tard un résumé lisible (appareil, profil actif, nombre de profils/images) au manifeste et à la liste, sans exposer de secrets.
- **NON EXÉCUTÉ** — aucun appel réseau de test, test, build, workflow Actions ou APK lancé pendant ce lot.

## Lots 412–413 — captures en attente et métadonnées des archives cloud (14/12/2026)

### Lot 412 — frontière réelle de transfert des captures

- **CONFIRMÉ DANS LE CODE** — l'export ZIP réécrit et embarque les images référencées par les analyses déjà présentes dans chaque `SavedPlayerProfile`.
- **CONFIRMÉ DANS LE CODE** — le snapshot historique des préférences exclut explicitement `pending_background_analyses`; les captures en attente dans cette file ne sont donc pas incluses comme travaux à reprendre sur la tablette.
- **CONFIRMÉ DANS LE CODE** — les fichiers temporaires/inbox de capture qui ne sont pas référencés par une analyse enregistrée ne sont pas parcourus comme une source autonome d'export.
- **CONSÉQUENCE** — le ZIP transfère les captures déjà rattachées à une analyse sauvegardée, mais ne garantit pas la migration des captures non traitées, en quarantaine ou en attente d'OCR.
- **DÉCISION DE SÉCURITÉ** — ne pas ajouter aveuglément toute l'inbox au ZIP : il faut d'abord définir un snapshot cohérent des files, préserver leur état et éviter de transférer des fichiers temporaires orphelins ou des captures en cours d'écriture.
- **À FAIRE** — concevoir un export explicite des captures en attente avec identifiant, état, horodatage, empreinte et fichier validé ; prévoir une restauration sans relancer deux fois une analyse et sans mélanger les profils.
- **NON EXÉCUTÉ** — aucun transfert réel ni test d'appareil n'a été lancé.

### Lot 413 — métadonnées du listing cloud

- **CONFIRMÉ DANS LE CODE** — le listing pagine sur le nombre brut de lignes renvoyées par Storage, avant filtrage des noms ZIP reconnus ; les pages pleines avancent de leur taille réelle et les chemins répétés interrompent le listing. Le correctif du lot 411 est bien présent dans `fetchPlayerProfileArchives()`.
- **POINT DE DURCISSEMENT** — une ligne dont le champ `metadata.size` est absent, mal typé ou non numérique reçoit actuellement la valeur de repli `0L` dans le modèle de liste. Le téléchargement refuse ensuite une taille hors plage, mais l'entrée invalide peut encore apparaître dans la liste et échouer seulement au clic.
- **RISQUE LIMITÉ** — ce comportement ne permet pas de restaurer un ZIP sans validation : le téléchargement exige une taille positive et plafonnée, un chemin lié au compte et une empreinte cohérente. Il dégrade surtout la qualité du listing et reporte l'erreur à l'action de téléchargement.
- **À FAIRE** — remplacer le repli silencieux par un rejet explicite de la ligne ou une erreur de listing, puis ajouter des tests pour taille absente, négative, fractionnaire, non numérique et supérieure à 160 Mio.
- **NON EXÉCUTÉ** — tests, build, Actions et APK non lancés.

### Lot 414 — rappel de périmètre

Le ZIP complet ne doit pas être décrit comme une copie bit-à-bit du téléphone : il transfère les profils, leurs analyses/images référencées, le Coach, les routines et les préférences de progression autorisées. Les secrets, sessions d'authentification, files de captures en attente et fichiers temporaires non référencés ne sont pas des données transférées par ce mécanisme. Le téléphone source reste intact.

### Lot 415 — validation stricte de la taille des archives cloud (14/12/2026)

- **CORRIGÉ DANS LE CODE** — `fetchPlayerProfileArchives()` ne remplace plus une métadonnée `size` absente ou non numérique par `0L`.
- **CORRIGÉ DANS LE CODE** — nouvelle fonction `parseCloudProfileArchiveSize()` : exige une valeur entière décimale, strictement positive et inférieure ou égale à 160 Mio ; les dépassements de capacité, valeurs négatives, nulles, fractionnaires et chaînes invalides sont rejetés.
- **TESTS AJOUTÉS** — tailles minimale et maximale, métadonnée absente, vide, zéro, négative, fractionnaire, non numérique, supérieure à la limite et dépassement de Long.
- **NON EXÉCUTÉ** — tests, compilation, build, workflow GitHub Actions et APK non lancés. Les tests sont écrits mais leur résultat reste à vérifier au lot K.


## Lot 1853–1872 — synchronisation automatique et identité de session (16/12/2026)

- **CODE PRÉSENT** — le lot multi-profils est épinglé à l'UUID du compte de départ ; chaque appel de synchronisation renouvelle la session et refuse un autre compte.
- **CODE PRÉSENT** — les états cloud sont séparés par profil et compte ; les listes affichées sont vidées lors d'un changement de session.
- **CODE PRÉSENT** — la sauvegarde légère vérifie l'appartenance locale, prépare un snapshot sous le verrou commun et utilise création sans écrasement ou mise à jour compare-and-swap.
- **LIMITE CONFIRMÉE** — le composant de sauvegarde cloud envoie les profils après action utilisateur. Son effet de session recharge les listes, mais ne synchronise pas automatiquement les profils locaux.
- **À FAIRE — PRIORITAIRE** — ajouter une file persistante WorkManager déclenchée après inscription/connexion et après autosauvegarde, avec reprise réseau/redémarrage, idempotence, contrôle d'identité par tâche et conflits explicites. Garder « Synchroniser maintenant ».
- **CODE PRÉSENT** — la quarantaine capture est bornée et conserve la source si le journal ne peut pas être écrit ; les autosauvegardes et restaurations partagent un verrou/générations.
- **NON EXÉCUTÉ** — aucun test, build, lint, APK ou transfert réel ; aucune donnée Supabase modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_1853_1872.md](PARALLEL_AUDIT_LOTS_1853_1872.md).


## Lot 1873–1892 — file automatique WorkManager (16/12/2026)

- Ajout de `CloudProfileAutoSyncWorker` avec WorkManager : déclenchement après authentification réussie et au retour dans l'application, réseau connecté requis et backoff exponentiel.
- Les données du travail contiennent uniquement l'UUID du compte, jamais les jetons. Chaque profil est revérifié contre la session active.
- Le Worker traite uniquement les profils non actifs explicitement rattachés au compte ; le profil actif reste traité par le flux autosave Compose existant afin d'éviter une course d'écritures.
- Les profils invités et historiques non rattachés sont ignorés, pas adoptés automatiquement.
- Les erreurs réseau/timeout/HTTP 5xx sont réessayées ; conflits de révision et changements de compte ne sont pas réessayés.
- Tests source-level ajoutés, non exécutés. La fermeture forcée, les scénarios multi-appareils et l'affichage du statut WorkManager restent à valider.
- Le Worker couvre les profils et la progression Coach, pas les images de captures ni l'archive ZIP complète.

Rapport : [PARALLEL_AUDIT_LOTS_1873_1892.md](PARALLEL_AUDIT_LOTS_1873_1892.md).


## Lots 1893–1912 — statuts visibles et déclenchement après adoption explicite (16/12/2026)

- L'écran de sauvegarde affiche les statuts cloud persistés par profil et compte, avec libellés dans les sept langues. Les statuts sont relus à l'ouverture et à l'action « Actualiser » ; l'observation en direct pendant que l'écran reste ouvert reste à faire.
- Après adoption explicitement confirmée et commit durable du marqueur de propriété, l'application programme le Worker du compte. Aucun déclenchement n'a lieu en cas d'échec de validation ou de commit.
- Le Worker continue d'exclure le profil actif pour éviter les courses avec l'autosave Compose ; sa migration vers une file persistante dédiée reste à faire.
- Tests source-level ajoutés, non exécutés. Aucun build, lint, APK ou workflow Actions.
- Aucune donnée Supabase ni donnée utilisateur locale n'a été modifiée par ce lot.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_1893_1912.md](PARALLEL_AUDIT_LOTS_1893_1912.md).


## Lots 1913–1932 — actualisation des statuts et contrôle de session à la reprise (16/12/2026)

- L'écran de sauvegarde relit désormais les statuts account-scoped toutes les deux secondes tant qu'il est affiché ; la boucle est annulée à la sortie de la composition ou au changement de compte/profils.
- Si la session change pendant l'affichage, les statuts sont vidés et l'ancienne lecture s'arrête.
- La reprise de l'application programme WorkManager uniquement si l'UUID Supabase est valide ; le Worker continue de revérifier compte et propriété avant tout transfert.
- Tests source-level ajoutés, non exécutés. Aucun build, lint, Actions ou APK.
- Aucune donnée Supabase ni donnée utilisateur locale modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_1913_1932.md](PARALLEL_AUDIT_LOTS_1913_1932.md).


## Lots 1933–1952 — conservation des demandes de synchronisation en attente (16/12/2026)

- **CORRIGÉ** — le travail unique par compte utilise maintenant `ExistingWorkPolicy.APPEND_OR_REPLACE` au lieu de `KEEP`. Une nouvelle demande reçue pendant qu'une synchronisation est déjà en cours n'est plus simplement ignorée : elle est conservée comme exécution suivante, après le travail courant, ou remplace la chaîne annulée/échouée selon la politique WorkManager.
- **PROTECTION CONSERVÉE** — chaque exécution relit les profils locaux sous `BackupStorageCoordinator`, contrôle la session et l'ownership avant envoi ; les profils invités et le profil actif restent exclus du Worker.
- **AUDIT IMPORTANT** — le profil actif est bien synchronisé par le flux autosave Compose après commit local durable ; il n'est pas encore migré vers WorkManager. Ses erreurs de synchronisation restent affichées comme statut/alerte et ne bénéficient pas encore d'une reprise persistante dédiée.
- **LIMITE RESTANTE** — les déclencheurs du Worker restent connexion/inscription, retour dans l'application et adoption explicite. Une file durable déclenchée après chaque modification de profil secondaire, et une reprise WorkManager propre au profil actif, restent à concevoir sans concurrence avec le flux Compose.
- **TEST AJOUTÉ** — le test de câblage vérifie la politique APPEND_OR_REPLACE et sa raison ; test non exécuté.
- **NON EXÉCUTÉ** — aucun test, build, lint, workflow Actions ou APK. Aucune donnée Supabase, session, sauvegarde ou donnée locale modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_1933_1952.md](PARALLEL_AUDIT_LOTS_1933_1952.md).


## Lots 1953–1972 — classification des conflits de synchronisation (16/12/2026)

- **CORRIGÉ** — la classification des erreurs vérifie désormais les conflits de révision et changements de compte avant la règle générale `IOException`. Un conflit enveloppé dans une exception d'E/S n'est donc plus réessayé aveuglément avec un snapshot potentiellement périmé.
- **TEST AJOUTÉ** — couvre explicitement une `IOException` de conflit (non réessayable) et une `IOException` réseau transitoire (réessayable).
- **PÉRIMÈTRE INCHANGÉ** — aucune modification du protocole CAS, de l'ownership, des profils actifs ou de la migration WorkManager ; aucun profil n'est automatiquement adopté.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, Actions et APK non lancés. Aucune donnée Supabase ni donnée locale modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_1953_1972.md](PARALLEL_AUDIT_LOTS_1953_1972.md).


## Lots 1973–1992 — cohérence durable des statuts cloud (16/12/2026)

- **CORRIGÉ** — le Worker vérifie maintenant le retour booléen du commit SharedPreferences avant de lancer une écriture réseau. Si le statut SYNCING ne peut pas être enregistré durablement, le transfert du profil ne démarre pas.
- **CORRIGÉ** — après une réponse distante réussie, le Worker vérifie également le commit du statut SYNCED. En cas d'échec local, le travail s'arrête en échec au lieu de présenter un succès local qui n'a pas été enregistré ; la prochaine exécution pourra réconcilier le snapshot distant.
- **PROTECTION** — une erreur de persistance du statut d'échec ne masque pas l'erreur réseau/conflit initiale. Les statuts restent séparés par profil et UUID de compte.
- **TEST AJOUTÉ** — vérifie l'ordre statut durable SYNCING → appel réseau → statut SYNCED et les branches d'échec ; test écrit mais non exécuté.
- **LIMITE CONSERVÉE** — le profil actif reste synchronisé par l'autosave Compose, et les profils invités/non adoptés restent exclus du Worker.
- **NON EXÉCUTÉ** — aucun test, compilation, build, lint, workflow Actions ou APK. Aucune donnée Supabase, session, sauvegarde ou donnée locale joueur modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_1973_1992.md](PARALLEL_AUDIT_LOTS_1973_1992.md).


## Lots 1993–2012 — reprise des erreurs transitoires du profil actif (16/12/2026)

- **CORRIGÉ** — le flux autosave Compose du profil actif classait auparavant toute erreur non-conflit en ERROR. Les erreurs reconnues comme temporaires (IOException réseau, timeout, HTTP 5xx, etc.) sont maintenant enregistrées en QUEUED ; les conflits restent CONFLICT et les autres erreurs restent ERROR.
- **CORRIGÉ** — l'interface distingue désormais l'échec de persistance du statut local de l'échec réseau initial, au lieu de laisser croire que le statut a bien été enregistré.
- **TESTS** — ajout d'un contrôle source-level pour le classement QUEUED et le signalement d'un échec d'écriture. Le test de durabilité Worker du groupe précédent a aussi été replacé à l'intérieur de la classe JUnit, où le runner peut le découvrir.
- **LIMITE CONSERVÉE** — le profil actif reste synchronisé par Compose ; le Worker ne l'envoie pas en parallèle. Le statut QUEUED n'est pas encore une garantie de reprise persistante du profil actif après fermeture forcée ; ce chantier reste ouvert.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, Actions et APK non lancés. Aucune donnée Supabase, session, sauvegarde ou donnée joueur modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_1993_2012.md](PARALLEL_AUDIT_LOTS_1993_2012.md).


## Lots 2013–2032 — sécurité après écriture distante réussie (16/12/2026)

- **AUDIT DU PROTOCOLE** — `syncGameAccountProfile()` effectue une création sans écrasement ou une mise à jour compare-and-swap fondée sur la révision `updated_at` lue juste avant l'envoi. Une révision concurrente entraîne un conflit explicite.
- **CORRECTION DE SÛRETÉ** — si l'écriture distante a réussi mais que le commit local du statut `SYNCED` échoue, le Worker ne relance plus aveuglément le même snapshot périmé. Une nouvelle tentative relirait la révision distante actuelle et pourrait remplacer une modification arrivée entre-temps. Le Worker termine donc sans rejouer ce payload ; le statut local peut rester `SYNCING` jusqu'à une prochaine actualisation/réconciliation.
- **TEST AJOUTÉ** — contrôle source-level de cette branche post-CAS afin d'empêcher une régression vers un retry aveugle. Test écrit, non exécuté.
- **LIMITE CONFIRMÉE** — cela ne résout pas encore la reprise persistante du profil actif après fermeture forcée. Le profil actif reste synchronisé par Compose et exclu du Worker pour éviter deux écrivains concurrents.
- **NON EXÉCUTÉ** — aucun test, compilation, build, lint, workflow Actions ou APK. Aucune donnée Supabase, session, sauvegarde ou donnée joueur modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2013_2032.md](PARALLEL_AUDIT_LOTS_2013_2032.md).


## Lots 2033–2052 — récupération des synchronisations secondaires interrompues (16/12/2026)

- **CORRIGÉ** — ajout de `CloudProfileSyncStatusStore.requeueStaleSyncing()`, atomique et limitée au statut du couple profil/compte demandé. Elle ne modifie que les états `SYNCING` dont l'horodatage est antérieur au seuil transmis ; un statut récent, un autre compte, un autre état ou un statut malformé reste inchangé.
- **CORRIGÉ** — l'écran de sauvegarde détecte les états `SYNCING` de plus de 15 minutes pour les profils secondaires uniquement. Après commit local réussi, il les repasse en `QUEUED` et programme le Worker du compte connecté.
- **PROTECTION** — le profil actif est explicitement exclu de cette récupération : il reste géré par l'autosave Compose et ne doit pas recevoir un second écrivain WorkManager. Le contrôle de session est revérifié avant l'enqueue.
- **TESTS AJOUTÉS** — seuil temporel, identité de compte, état non éligible et absence de récupération répétée ; contrôle du câblage UI et de l'exclusion du profil actif. Tests écrits, non exécutés.
- **LIMITE** — la récupération concerne uniquement les profils secondaires. La reprise durable du profil actif après fermeture forcée exige encore une file/outbox dédiée et une stratégie de propriété d'écriture ; elle n'est pas déclarée résolue.
- **NON EXÉCUTÉ** — aucun test, compilation, build, lint, workflow Actions ou APK. Aucune donnée Supabase, session, sauvegarde ou donnée joueur modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2033_2052.md](PARALLEL_AUDIT_LOTS_2033_2052.md).


## Lots 2053–2072 — fondation de file persistante pour le profil actif (16/12/2026)

- **NOUVEAU** — `CloudProfilePendingSnapshotStore` stocke un snapshot JSON immuable par couple profil/compte dans `noBackupFilesDir`, via `AtomicFile` pour éviter un fichier partiellement écrit après arrêt du processus.
- **SÉCURITÉ** — le fichier ne contient que l'identité du profil, l'UUID du compte, la génération, l'horodatage et le payload ; aucun access token ou refresh token. Contrôle du format des identifiants, génération strictement positive et limite de 750 000 octets.
- **PROTECTION CONTRE LES COURSES** — `clearIfGeneration()` ne peut supprimer qu'exactement la génération acquittée ; une génération plus récente reste intacte.
- **TESTS AJOUTÉS** — persistance après recréation du store, isolation compte/profil, protection d'une génération récente et limites de taille. Tests écrits, non exécutés.
- **ÉTAT D'INTÉGRATION** — fondation de stockage créée, mais elle n'est pas encore branchée à l'autosave Compose ni consommée par WorkManager. Elle ne constitue donc pas encore une reprise automatique du profil actif. L'intégration et la réconciliation CAS restent les étapes suivantes.
- **NON EXÉCUTÉ** — aucun test, compilation, build, lint, workflow Actions ou APK. Aucune donnée Supabase, session, sauvegarde ou donnée joueur modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2053_2072.md](PARALLEL_AUDIT_LOTS_2053_2072.md).


## Lots 2073–2092 — durcissement des générations de l'outbox (16/12/2026)

- **CORRIGÉ** — génération allouée depuis un compteur atomique persistant distinct du payload. Le numéro ne repart pas à zéro lorsque le snapshot est acquitté/supprimé.
- **CORRIGÉ** — rejet des générations anciennes ou dupliquées ; une écriture plus ancienne ne peut pas remplacer un snapshot récent.
- **CORRIGÉ** — si un fichier snapshot est présent mais illisible/corrompu (y compris le backup `.bak` d'AtomicFile), les nouvelles écritures sont bloquées au lieu d'écraser silencieusement les données en attente.
- **CORRIGÉ** — validation de l'objet JSON et de sa taille avant écriture et après lecture.
- **TESTS AJOUTÉS** — compteur qui survit à la recréation du store et à l'acquittement, refus d'une génération ancienne, refus d'un snapshot corrompu et refus du JSON invalide.
- **LIMITE CONSERVÉE** — l'outbox reste une fondation non intégrée à l'autosave Compose et au Worker. Aucun transfert automatique du profil actif n'est activé à ce stade.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, Actions et APK non lancés ; aucune donnée Supabase ou joueur modifiée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2073_2092.md](PARALLEL_AUDIT_LOTS_2073_2092.md).


## Groupe 2093–2112 — audit de raccordement de l'outbox et arbitrage mono-écrivain (16/12/2026)

### Constat vérifié sur la branche `android/rebuild-from-main`

- `CloudProfilePendingSnapshotStore` possède un stockage atomique local, une génération persistante par couple compte/profil, une validation JSON et une suppression conditionnée à la génération exacte.
- Le flux d'autosave de `LandsOfJailApp` (UI Compose) persiste d'abord les profils localement, puis effectue encore lui-même l'appel réseau `syncGameAccountProfile` après un délai de 900 ms.
- `CloudProfileAutoSyncWorker` relit les profils secondaires depuis les préférences et les synchronise directement. Il exclut explicitement le profil actif.
- Le Worker ne lit pas encore `CloudProfilePendingSnapshotStore`; l'autosave Compose n'y écrit pas non plus. Le stockage outbox est donc une fondation non raccordée.
- Les appels distants existants passent par le contrôle de session et le compare-and-swap de révision Supabase. Ces protections doivent rester obligatoires pour tout futur consommateur de l'outbox.

### Décision de sécurité

Aucun basculement automatique vers WorkManager n'est activé dans ce groupe. Le simple fait d'ajouter un lecteur d'outbox au Worker, sans supprimer l'écrivain réseau Compose et sans mécanisme d'acquittement durable, pourrait provoquer deux envois concurrents ou rejouer un snapshot déjà accepté par Supabase. Une génération locale seule ne suffit pas à prouver qu'un envoi distant est terminé.

### Contrat nécessaire avant raccordement actif

1. Compose reste le seul producteur de snapshots : après commit local réussi, il écrit un payload cloud validé dans l'outbox, épinglé à l'UUID de session et à l'ID du profil.
2. Compose ne fait plus d'appel réseau direct pour ce profil une fois la bascule activée ; il ne fait que programmer le travail unique du compte.
3. Un seul Worker par compte consomme les snapshots, vérifie à nouveau la session et l'ownership avant tout envoi, puis appelle le chemin Supabase compare-and-swap existant.
4. Le payload envoyé est immuable et borné à 750 000 octets ; il ne contient ni jeton ni URI d'image locale.
5. L'acquittement local doit être durable et idempotent : enregistrer l'identité de la génération acquittée avant le nettoyage du fichier, puis ne jamais rejouer une génération acquittée même si le processus s'arrête entre ces deux opérations.
6. Si un snapshot plus récent est écrit pendant un envoi, l'acquittement de l'ancienne génération ne doit jamais effacer le nouveau snapshot.
7. Les conflits de révision et changements de compte sont terminaux ; les erreurs réseau transitoires peuvent être réessayées, sans relecture aveugle d'un payload ancien après succès distant.
8. Les profils invités ou historiques non explicitement adoptés restent exclus ; un changement de compte ne transfère jamais la propriété d'un profil.

### Lots couverts dans ce groupe

- 2093–2096 : cartographie des producteurs et consommateurs réels ;
- 2097–2100 : invariants de session et d'ownership ;
- 2101–2104 : ordre génération, CAS et acquittement ;
- 2105–2108 : interruption processus, reprise et idempotence ;
- 2109–2112 : critères de tests et plan de bascule.

### Résultat et limites

- **AUDIT TERMINÉ** — le raccordement n'est pas encore implémenté ; l'outbox n'est pas consommée par WorkManager.
- **AUCUN COMPORTEMENT RUNTIME MODIFIÉ** — aucune modification des profils, des sessions, de Supabase ou des données joueur.
- **TESTS NON EXÉCUTÉS** — aucun test, build, lint, workflow Actions ou APK lancé.
- **MAIN INCHANGÉE** — le travail est limité à la branche de travail.
- **PROCHAINE ÉTAPE** — implémenter l'acquittement durable idempotent et les tests de panne avant de commuter l'autosave actif de Compose vers WorkManager.


## Groupe 2113–2132 — acquittement durable de l'outbox (16/12/2026)

### Code ajouté
- **CODE PRÉSENT** — `CloudProfilePendingSnapshotStore` possède maintenant un second journal atomique `.acknowledged`, distinct du compteur `.generation`.
- **CODE PRÉSENT** — `acknowledgeIfGeneration()` vérifie la génération courante, écrit d'abord l'acquittement de façon atomique, puis supprime le payload.
- **CODE PRÉSENT** — si le processus s'arrête après l'écriture du journal mais avant la suppression du payload, `read()` reconnaît la génération déjà acquittée et termine le nettoyage sans exposer ce payload au consommateur.
- **CODE PRÉSENT** — `write()` et `writeNext()` tiennent compte de la dernière génération acquittée ; une génération déjà acceptée ne peut pas être réutilisée.
- **COMPATIBILITÉ** — `clearIfGeneration()` reste disponible, mais délègue désormais à l'acquittement durable plutôt qu'à une suppression non journalisée.
- **TEST AJOUTÉ** — recréation du store après acquittement, refus d'une ancienne génération et allocation de la génération suivante.

### Limites restantes
- **NON RACCORDE** — Compose n'écrit toujours pas dans l'outbox et WorkManager ne la consomme toujours pas ; aucun envoi réseau n'a été déplacé dans ce groupe.
- **À TESTER** — le test de panne exactement entre le commit du journal d'acquittement et le nettoyage physique doit être complété par injection de panne ; le test ajouté couvre la persistance du journal et la non-réutilisation après recréation.
- **NON EXÉCUTÉ** — tests, build, lint, GitHub Actions et APK non lancés.
- **AUCUNE DONNÉE RÉELLE MODIFIÉE** — pas de profil, session, compte ou données Supabase touchés ; `main` reste inchangée.

## Groupe 2133–2152 — tests de reprise après interruption de l'acquittement (16/12/2026)

- **TEST AJOUTÉ** — simulation du crash après écriture durable du journal `.acknowledged` et avant suppression du payload : à la recréation du store, `read()` doit masquer le snapshot acquitté, terminer le nettoyage, puis allouer une génération strictement supérieure.
- **TEST AJOUTÉ** — journal d'acquittement corrompu : lecture et allocation suivante échouent de manière fermée ; le payload reste présent et n'est pas écrasé silencieusement.
- **TESTS NON EXÉCUTÉS** — ces scénarios sont ajoutés au code de test mais n'ont pas été lancés selon la règle de ne pas démarrer la validation globale avant la fin des groupes.
- **RACCORDEMENT NON EFFECTUÉ** — Compose n'écrit toujours pas dans l'outbox et WorkManager ne la consomme pas. Aucun comportement réseau n'a changé.
- **POINT DE CONCURRENCE À TRAITER AVANT BASCULE** — `@Synchronized` protège les appels sur une instance du store ; cela ne constitue pas un verrou global entre plusieurs instances du store. Le futur raccordement doit garantir un seul consommateur et un seul producteur effectif, ou introduire une primitive de verrouillage inter-instance/processus.
- Aucun profil, compte, session ou donnée Supabase modifié ; aucun build, lint, Actions ou APK ; `main` inchangée.

## Groupe 2153–2172 — sérialisation entre instances du store (16/12/2026)

- **CORRECTION** — les opérations publiques du `CloudProfilePendingSnapshotStore` utilisent désormais un verrou partagé par chemin de fichier et profil/compte. Deux instances distinctes dans le même processus se coordonnent donc sur le même verrou ; les appels imbriqués restent possibles grâce au moniteur JVM réentrant.
- **TEST AJOUTÉ** — deux instances allouent simultanément une génération ; le test attend deux générations distinctes et monotones (2 puis 3), sans écrasement par collision.
- **LIMITE EXPLICITE** — ce verrou est inter-instance dans un même processus Android, pas inter-processus. Aucun `FileLock` n'est ajouté ici. Avant d'activer plusieurs processus applicatifs ou plusieurs consommateurs hors du processus unique, il faudra un verrou OS/inter-processus ou garantir formellement l'unicité du consommateur.
- **NON RACCORDE** — Compose n'écrit toujours pas dans l'outbox et WorkManager ne la consomme toujours pas ; aucun changement de synchronisation réseau.
- Tests écrits mais non exécutés. Aucun profil, compte, session ou donnée Supabase modifié. Aucun build, lint, Actions ou APK. `main` inchangée.

## Groupe 2173–2192 — verrou OS inter-processus (16/12/2026)

- **CORRECTION** — le verrou partagé en mémoire est maintenant un `ReentrantLock` équitable par chemin/compte/profil ; il sérialise les instances du même processus.
- **PROTECTION INTER-PROCESSUS** — chaque opération extérieure acquiert également un `FileChannel.lock()` sur un fichier `.lock` stable, dans le répertoire privé `noBackupFilesDir`. Les appels imbriqués réutilisent le verrou OS extérieur et ne tentent pas de le réacquérir.
- **TEST AJOUTÉ** — vérifie la création et la stabilité du fichier de verrouillage, ainsi que l'isolation du nom entre comptes. Le test concurrent multi-instance précédent reste en place.
- **LIMITES** — les tests ne lancent pas deux processus Android réels ; ils ne prouvent donc pas encore le comportement du verrou OS sous contention inter-processus. Le fichier `.lock` ne doit pas être supprimé pendant que des opérations peuvent être actives, car recréer l'inode pourrait scinder la coordination.
- **NON RACCORDE** — Compose n'écrit toujours pas dans l'outbox et WorkManager ne la consomme toujours pas. Aucun changement de réseau ni de données.
- Tests écrits mais non exécutés. Aucun profil, compte, session ou donnée Supabase modifié. Aucun build, lint, Actions ou APK. `main` inchangée.
## Groupe 2193–2212 — verrou OS appliqué à toutes les opérations publiques (16/12/2026)

- **CORRECTION** — l'audit du code a révélé que `writeNext()` utilisait bien `withStoreLock()`, mais que les appels directs à `write()`, `read()` et `acknowledgeIfGeneration()` n'acquéraient que le verrou JVM. Ces chemins pouvaient donc contourner le `FileChannel.lock()` inter-processus.
- **CORRIGÉ** — les quatre points d'entrée publics passent maintenant par le même `withStoreLock()`. Les appels imbriqués réutilisent le verrou extérieur via le compteur de réentrance et n'ouvrent pas un second `FileLock`.
- **TEST AJOUTÉ** — un test de non-régression appelle directement `write()`, `read()` et `acknowledgeIfGeneration()` et vérifie que le fichier de verrouillage OS stable est créé et conservé. Test écrit mais non exécuté.
- **LIMITE** — ce test ne lance toujours pas deux processus Android réels ; la contention OS inter-processus reste à valider lors de la phase de tests globaux/appareil.
- **RACCORDEMENT NON EFFECTUÉ** — Compose n'écrit toujours pas dans l'outbox et WorkManager ne la consomme toujours pas. Aucun changement de réseau, d'ownership ou de données.
- **NON EXÉCUTÉ** — aucun test, compilation, build, lint, workflow Actions ou APK. Aucune donnée Supabase, session, profil ou sauvegarde joueur modifiée. `main` inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2193_2212.md](PARALLEL_AUDIT_LOTS_2193_2212.md).

## Groupe 2213–2232 — verrouillage des invariants avant bascule du profil actif (16/12/2026)

- **AUDIT CONFIRMÉ** — `LandsOfJailApp` conserve actuellement l'appel réseau direct `syncGameAccountProfile()` après l'autosave local et le délai de 900 ms. `CloudProfileAutoSyncWorker` exclut explicitement le profil actif et ne consomme pas `CloudProfilePendingSnapshotStore`.
- **DÉCISION DE SÉCURITÉ** — aucune bascule vers WorkManager dans ce groupe. Tant que l'écrivain Compose n'est pas désactivé de façon atomique, ajouter le Worker sur le profil actif créerait un risque de double envoi/CAS concurrent et de rejeu d'un snapshot ancien.
- **TEST RENFORCÉ** — le test de câblage vérifie que `writeNext`, `write`, `read` et `acknowledgeIfGeneration` entrent tous par `withStoreLock()` et qu'aucun ne revient au verrou JVM seul.
- **TEST DE GARDE-FOU AJOUTÉ** — vérifie que Compose reste l'écrivain réseau du profil actif, que le Worker l'exclut et que le Worker ne consomme pas prématurément l'outbox. Le test empêche une activation partielle dangereuse.
- **CLARIFICATION DU TEST PRÉCÉDENT** — le test de stabilité du fichier `.lock` est renommé pour ne revendiquer que la création/stabilité du fichier par `writeNext`; il ne prétend pas prouver que chaque méthode acquiert le verrou OS. La vérification des points d'entrée est désormais un contrôle source-level distinct.
- **PROCHAIN CONTRAT DE BASCULE** — sérialiser le snapshot cloud complet (profil + progression) après commit local; écrire l'outbox sous l'identité de compte vérifiée; désactiver l'appel réseau Compose avant d'autoriser le Worker à consommer; acquitter uniquement après succès CAS distant; garder conflits terminaux et revalider session/ownership avant et après envoi.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, Actions et APK non lancés. Aucun profil, compte, session ou contenu Supabase modifié. `main` inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2213_2232.md](PARALLEL_AUDIT_LOTS_2213_2232.md).


## Groupe 2233–2252 — intégrité du compteur de générations outbox (16/12/2026)

- TEST AJOUTÉ — un compteur .generation illisible doit faire échouer writeNext() et write() de façon fermée ; le snapshot déjà en attente reste intact et lisible.
- TEST AJOUTÉ — une génération égale à Long.MAX_VALUE ne doit jamais reboucler vers une petite valeur ni permettre la réutilisation d'une ancienne génération ; Math.addExact doit conduire à un refus propre.
- PÉRIMÈTRE — tests Robolectric uniquement. Aucun changement de comportement de production, aucun branchement du Worker sur l'outbox et aucun basculement du writer actif Compose.
- GARDE-FOU CONSERVÉ — ne pas autoriser le Worker à consommer l'outbox tant que le writer réseau Compose du profil actif n'a pas été retiré dans un transfert coordonné à écrivain unique.
- NON EXÉCUTÉ — tests, build, lint, Actions et APK non lancés conformément à l'ordre de travail demandé.
- DONNÉES — aucun profil, compte, session, sauvegarde locale ou donnée Supabase modifié ou supprimé.
- BRANCHES — main reste inchangée ; travail limité à android/rebuild-from-main.
- À SUIVRE — intégrer le producteur outbox et le consommateur Worker dans une migration atomique, puis valider le scénario multi-processus avant toute activation.

## Groupe 2253–2272 — intégrité de l'enveloppe des snapshots en attente (16/12/2026)

- **TEST AJOUTÉ — identité de l'enveloppe** : un fichier dont le `profileId` ou le `accountId` interne ne correspond plus au couple attendu est refusé à la lecture. Le fichier rejeté reste présent pour éviter une suppression silencieuse d'une donnée à diagnostiquer.
- **TEST AJOUTÉ — métadonnées invalides** : un horodatage négatif rend l'enveloppe illisible ; le snapshot n'est pas accepté et le fichier reste disponible.
- **TEST AJOUTÉ — acquittement en avance** : si le journal durable indique une génération déjà acquittée supérieure à celle du payload resté sur disque, la lecture masque et nettoie ce payload obsolète ; la génération suivante repart strictement au-dessus du journal.
- **PÉRIMÈTRE** : trois tests Robolectric ajoutés dans `CloudProfilePendingSnapshotStoreTest.kt`. Aucun changement du code de production et aucun raccordement du Worker à l'outbox dans ce groupe.
- **GARDE-FOU** : le profil actif reste synchronisé par Compose ; le Worker continue d'exclure ce profil. Aucun double écrivain n'a été activé.
- **NON EXÉCUTÉ** : tests, compilation, build, lint, GitHub Actions et APK non lancés, conformément à l'ordre de travail.
- **DONNÉES** : aucun profil, compte, session, sauvegarde utilisateur ou donnée Supabase modifié ou supprimé.
- **BRANCHES** : modifications limitées à `android/rebuild-from-main` ; `main` reste inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2253_2272.md](PARALLEL_AUDIT_LOTS_2253_2272.md).

## Groupe 2273–2292 — validation avant nettoyage de l'outbox (16/12/2026)

- **CORRIGÉ** — `CloudProfilePendingSnapshotStore.read()` valide désormais l'identité profil/compte, la génération, l'horodatage et le payload JSON avant de consulter le journal d'acquittement et de supprimer un snapshot acquitté.
- **RISQUE ÉCARTÉ** — un fichier falsifié avec un identifiant de profil étranger et une génération artificiellement basse ne peut plus être supprimé par le chemin de nettoyage des acquittements.
- **TEST AJOUTÉ** — `tamperedEnvelopeIsNotDeletedByAcknowledgementCleanup()` place un journal d'acquittement avancé, forge une enveloppe de profil étranger et vérifie que la lecture la refuse sans effacer le fichier.
- **GARDE-FOU CONSERVÉ** — les enveloppes valides déjà acquittées sont toujours nettoyées après interruption, puis la génération suivante reste supérieure au journal durable.
- **PÉRIMÈTRE** — un correctif de production et un test Robolectric. Aucun changement de producteur Compose, aucun consommateur Worker ajouté.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, Actions et APK non lancés.
- **DONNÉES** — aucune donnée de compte, profil, session, sauvegarde ou Supabase modifiée ou supprimée.
- **BRANCHES** — branche de travail uniquement ; `main` reste inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2273_2292.md](PARALLEL_AUDIT_LOTS_2273_2292.md).

## Groupe 2293–2312 — validation stricte des nombres dans l'enveloppe (16/12/2026)

- **CORRIGÉ** — le décodage de `generation` et `savedAtMs` utilise maintenant une conversion numérique exacte (`BigDecimal.longValueExact`) au lieu de `JSONObject.getLong`, qui peut accepter des chaînes numériques ou tronquer des valeurs décimales.
- **PROTECTION** — une enveloppe avec génération ou horodatage sous forme de chaîne, ou avec une fraction, est refusée avant la logique d'acquittement et de nettoyage.
- **TEST AJOUTÉ** — `numericEnvelopeFieldsRejectStringsAndFractionalValues()` couvre quatre variantes invalides et vérifie que le fichier rejeté est conservé.
- **PÉRIMÈTRE** — un correctif de production et un test Robolectric. Le chemin Compose et le Worker ne sont pas modifiés ; aucune bascule de producteur.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, Actions et APK non lancés.
- **DONNÉES** — aucune donnée de compte, profil, session, sauvegarde ou Supabase modifiée ou supprimée.
- **BRANCHES** — travail limité à `android/rebuild-from-main` ; `main` reste inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2293_2312.md](PARALLEL_AUDIT_LOTS_2293_2312.md).


## Groupe 2313–2332 — horodatages stricts des statuts cloud (16/12/2026)

- **CORRIGÉ** — `CloudProfileSyncStatusStore.parse()` lit maintenant `updatedAtMs` comme un entier exact via `BigDecimal.longValueExact()`.
- **PROTECTION** — les horodatages JSON sous forme de chaîne, fractionnaires ou hors plage de `Long` sont rejetés ; le statut invalide n'est pas présenté comme un état fiable et sa valeur persistée est conservée pour diagnostic.
- **TEST AJOUTÉ** — `statusTimestampRejectsStringsFractionsAndOverflow()` couvre ces trois cas.
- **PÉRIMÈTRE** — statut UI uniquement ; aucune transition de synchronisation, logique Worker, donnée utilisateur ou donnée Supabase modifiée.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, Actions et APK non lancés.
- **BRANCHES** — travail sur `android/rebuild-from-main`, `main` inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2313_2332.md](PARALLEL_AUDIT_LOTS_2313_2332.md).


## Groupe 2333–2352 — libellé de secours Coach localisé (16/12/2026)

- **CORRIGÉ** — le titre du Coach du tableau de bord accepte désormais un libellé de secours localisé lorsque le profil n'a pas encore d'alliance.
- **SEPT LANGUES** — le tableau de bord fournit les libellés FR/EN/DE/TR/RU/ZH/IT ; les noms d'alliance restent prioritaires et gardent le format `Nom Coach` (ex. YRo Coach).
- **TESTS AJOUTÉS** — couverture des libellés localisés vides, du repli sûr sur `Coach`, et de la priorité du nom d'alliance.
- **PÉRIMÈTRE** — uniquement le titre de la carte Coach du tableau de bord ; aucun changement de compte, profil, sauvegarde ou cloud.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, Actions et APK non lancés.
- **BRANCHES** — travail sur `android/rebuild-from-main`, `main` inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2333_2352.md](PARALLEL_AUDIT_LOTS_2333_2352.md).


## Groupe 2573–2592 — validation exacte des champs du manifeste ZIP (16/12/2026)

- **CORRIGÉ** — la version et le nombre d'images du manifeste ne passent plus par `JSONObject.optInt`, qui pouvait convertir des chaînes numériques ou tronquer des fractions.
- **VALIDATION STRICTE** — `version` doit être l'entier exact `1`; `image_count` doit être un entier non négatif exactement égal au nombre d'entrées image réellement lues. Les chaînes, fractions, valeurs négatives et dépassements de `Long` sont rejetés.
- **TEST AJOUTÉ** — `zipManifestVersionAndImageCountRequireExactNonNegativeIntegers()` couvre les cas valides, chaînes, fractions, négatifs, dépassements et désaccord du nombre d'images.
- **GARDE-FOUS CONSERVÉS** — contrôles du répertoire central ZIP, des noms d'entrées, des limites physiques/décompressées, des SHA-256 et de l'identité des profils.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, GitHub Actions et APK non lancés avant la fin des groupes.
- **DONNÉES** — aucun profil, capture locale, compte, session ou contenu Supabase modifié.
- **BRANCHES** — travail sur `android/rebuild-from-main`, `main` inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2573_2592.md](PARALLEL_AUDIT_LOTS_2573_2592.md).


## Groupe 2593–2612 — validation stricte des empreintes du manifeste ZIP (16/12/2026)

- **CORRIGÉ** — chaque valeur de `checksums_sha256` est maintenant vérifiée avant le calcul/comparaison des empreintes : elle doit être une chaîne de 64 caractères hexadécimaux (majuscules ou minuscules acceptées).
- **REJET EXPLICITE** — valeurs absentes, nulles, booléennes, numériques, trop courtes ou contenant des caractères non hexadécimaux sont refusées avant la restauration.
- **TEST AJOUTÉ** — `backupChecksumManifestRequires64CharacterHexStrings()` couvre une empreinte valide et les types/formats invalides.
- **RESTAURATION** — le contrôle intervient avant le décodage du contenu joueur et avant toute publication des références de captures dans les préférences.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, GitHub Actions et APK non lancés avant la clôture des groupes.
- **DONNÉES** — aucun profil, fichier de capture, compte, session ou contenu Supabase modifié.
- **BRANCHES** — travail sur `android/rebuild-from-main`, `main` inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2593_2612.md](PARALLEL_AUDIT_LOTS_2593_2612.md).


## Groupe 2713–2732 — lecture bornée de la file cloud locale (16/12/2026)

- **CORRIGÉ** — `CloudProfilePendingSnapshotStore.read()` ne charge plus le fichier d'enveloppe avec `readBytes()` sans limite ; lecture progressive plafonnée à 4 504 096 octets avant décodage JSON.
- **JUSTIFICATION** — la limite tient compte du plafond de 750 000 octets du payload et de son expansion possible lors de l'échappement JSON (jusqu'à six fois), avec une marge pour l'enveloppe.
- **ÉCHEC SÛR** — un fichier dépassant cette limite est refusé et conservé pour diagnostic ; aucune suppression ni substitution du snapshot n'est déclenchée.
- **TEST AJOUTÉ** — `oversizedSerializedSnapshotIsRejectedWithoutUnboundedReadOrDeletion()` injecte un fichier de 4 600 000 octets et vérifie son rejet et sa conservation.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, Actions et APK non lancés.
- **DONNÉES** — aucune donnée de profil, compte, session ou Supabase modifiée.
- **BRANCHES** — travail sur `android/rebuild-from-main`, `main` inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2713_2732.md](PARALLEL_AUDIT_LOTS_2713_2732.md).


## Groupe 2733–2752 — borne de lecture de la file d'analyse des captures (16/12/2026)

- **CORRECTION** — `loadPersistedAnalysisQueue()` rejette maintenant une file JSON persistée de plus de 1 048 576 caractères avant de construire le `JSONArray` et son graphe d'objets secondaire.
- **PRÉSERVATION** — la valeur originale de `queue_<profil>` n'est ni remplacée ni supprimée. Une quarantaine compacte enregistre la raison et la longueur, sans recopier une seconde fois une chaîne potentiellement volumineuse.
- **GARDE-FOU** — la présence de cette quarantaine continue de bloquer l'export/restauration ZIP ; le cas surdimensionné ne peut donc pas être silencieusement omis d'une sauvegarde.
- **TESTS AJOUTÉS** — rejet avant parsing, conservation exacte de la file originale et conservation d'une quarantaine antérieure. Tests écrits mais non exécutés.
- **PÉRIMÈTRE** — lecture locale de la file de captures uniquement ; aucun changement du transfert réseau, du Worker ou de l'outbox cloud.
- **NON EXÉCUTÉ** — aucun test, compilation, build, lint, GitHub Actions ou APK.
- **DONNÉES** — aucune capture, file réelle, profil, compte, session ou donnée Supabase modifiée ; `main` reste inchangée.


## Groupe 2753–2772 — contrôle symétrique à l'écriture de la file de captures (16/12/2026)

- **CORRECTION** — `persistAnalysisQueue()` estime de manière conservatrice la taille maximale du JSON sérialisé avant de construire le `JSONArray`. Chaque chaîne est comptée avec un facteur d'échappement maximal prudent et une marge structurelle par entrée.
- **COHÉRENCE** — une file qui dépasserait la limite de lecture de 1 048 576 caractères est refusée dès l'écriture. Le snapshot précédent dans SharedPreferences n'est pas remplacé.
- **TESTS AJOUTÉS** — rejet d'une écriture surdimensionnée avec conservation de la valeur précédente ; acceptation d'une petite file valide.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, GitHub Actions et APK non lancés.
- **PÉRIMÈTRE** — sérialisation locale uniquement ; aucun raccordement du Worker à l'outbox et aucun changement réseau.
- Aucune capture réelle, file utilisateur, profil, compte, session ou donnée Supabase modifiée ; `main` reste inchangée.


## Groupe 2773–2792 — isolation des clés de file de captures par profil (16/12/2026)

- CORRECTION — validation de l'identifiant de profil avant toute lecture ou écriture de queue_<profileId>. La règle reprend le format stable déjà appliqué au registre d'ownership : 8 à 80 caractères ASCII alphanumériques, tiret ou soulignement.
- COLLISION ÉVITÉE — les identifiants commençant par corrupt_backup_ sont refusés pour les files normales, car leur clé queue_corrupt_backup_… appartient à l'espace réservé aux journaux de quarantaine et est exclue des files actives par les parcours de nettoyage/export.
- ÉCHEC SÛR — une lecture avec identifiant invalide renvoie une file vide sans toucher aux préférences ; une écriture est refusée avant sérialisation et conserve toute file existante.
- TESTS AJOUTÉS — identifiants vides, trop courts et préfixe réservé refusés ; identifiants stables ordinaires acceptés ; vérification que les préférences existantes ne sont ni remplacées ni créées sous des clés ambiguës.
- PÉRIMÈTRE — clés locales de files de captures uniquement. Aucun fichier image, profil, compte, session ou contenu Supabase modifié.
- NON EXÉCUTÉ — tests, compilation, build, lint, GitHub Actions et APK non lancés, conformément à l'ordre de travail.
- main reste inchangée.


## Groupe 2793–2812 — localisation italienne de l'écran Coach tactique (16/12/2026)

- CORRECTION — la fonction locale de traduction de AdviceScreen utilisait une référence italienne non définie et ne disposait pas d'argument IT pour ses libellés. Extraction d'un résolveur explicite à sept langues et passage de chaque libellé de cet écran à une traduction italienne dédiée.
- COUVERTURE — rôles, journal Gorilla, saisie des dégâts/ratios, historique, confirmation d'effacement, missions Tumulte, positions, capacité de marche, synthèse et sources.
- TESTS — correction de la structure du fichier de test du Coach (le test Trial Cage était hors de la classe) et ajout d'un test de sélection des sept langues, dont l'italien. Tests écrits mais non exécutés.
- PÉRIMÈTRE — libellés de l'écran Coach tactique uniquement ; aucune règle de combat, donnée de joueur, profil, compte, session ou donnée Supabase modifiée.
- NON EXÉCUTÉ — tests, compilation, build, lint, GitHub Actions et APK non lancés. main inchangée.


## Groupe 2813–2832 — cohérence régionale du Coach de progression (16/12/2026)

- CORRECTION — les quantités de ressources et coûts affichées par le Coach de progression utilisent désormais le format numérique de la langue sélectionnée (FR, EN, DE, TR, RU, ZH ou IT), et non la locale système du téléphone.
- ERREUR DE CHARGEMENT — le message de repli qui était toujours en français est remplacé par un message générique localisé dans les sept langues. Le détail brut de l'exception n'est plus affiché à l'utilisateur.
- TESTS AJOUTÉS — vérification du formatage pour les sept locales et du message d'échec de chargement dans les sept langues. Tests écrits, non exécutés.
- PÉRIMÈTRE — présentation et messages d'état du Coach de progression ; aucun calcul de coûts, donnée de profil, capture ou synchronisation cloud modifié.
- NON EXÉCUTÉ — tests, compilation, build, lint, GitHub Actions et APK non lancés. main inchangée.



## Groupe 2893–2912 — limite réelle en octets UTF-8 pour la file de captures (16/12/2026)

- **DÉFAUT CORRIGÉ** — `CaptureInboxValueParser.parse()` comparait la longueur UTF-16 de la chaîne à la limite annoncée en octets. Les caractères multioctets pouvaient donc faire dépasser la limite mémoire prévue sans déclencher le rejet préalable.
- **CORRECTION** — comptage UTF-8 progressif directement sur les caractères, avec arrêt dès le dépassement ; aucune copie `ByteArray` complète n'est créée pour effectuer le contrôle. Les paires de substitution UTF-16 valides comptent quatre octets ; les substituts isolés suivent le remplacement UTF-8.
- **PRÉSERVATION** — une file au-delà de 1 Mio UTF-8 est rejetée avant parsing JSON et ne retourne aucune ligne partielle.
- **TEST AJOUTÉ** — une entrée contenant beaucoup de caractères chinois reste sous 1 Mio de caractères mais dépasse 1 Mio d'octets UTF-8 ; le parseur doit la refuser avant de conserver une URI valide placée au début. Test écrit, non exécuté.
- **PÉRIMÈTRE** — parsing local de la file de captures uniquement ; aucun changement du transfert réseau, du Worker, de l'outbox ou des données de profil.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, GitHub Actions et APK non lancés, conformément à l'ordre de travail.
- **DONNÉES** — aucune capture réelle, file utilisateur, profil, compte, session ou donnée Supabase modifiée ; `main` reste inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2893_2912.md](PARALLEL_AUDIT_LOTS_2893_2912.md).



## Groupe 2913–2932 — décodage strict des enveloppes de la file cloud (16/12/2026)

- **DÉFAUT CORRIGÉ** — la lecture de l'enveloppe bornée convertissait les octets avec le décodeur UTF-8 permissif de `String`, qui remplace silencieusement les séquences mal formées par le caractère U+FFFD. Un fichier altéré pouvait donc être interprété comme du texte JSON valide après substitution.
- **CORRECTION** — `CloudProfilePendingSnapshotStore.readBoundedText()` utilise maintenant un `CharsetDecoder` configuré en `REPORT` pour les séquences mal formées ou non représentables. Le contrôle de taille en flux reste inchangé.
- **ÉCHEC SÛR** — une enveloppe contenant des octets UTF-8 invalides est rejetée par le chemin de lecture existant ; le fichier source reste conservé pour diagnostic et n'est pas restauré ni supprimé comme accusé de réception.
- **TEST AJOUTÉ** — création d'une enveloppe JSON dont le contenu interne contient une séquence UTF-8 tronquée ; le test vérifie le rejet et la conservation du fichier. Test écrit, non exécuté.
- **PÉRIMÈTRE** — décodage local des enveloppes de l'outbox cloud ; aucun changement de protocole réseau, Worker, génération, accusé de réception ou donnée de profil.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, GitHub Actions et APK non lancés.
- **DONNÉES** — aucune donnée de profil, compte, session ou Supabase modifiée ; `main` reste inchangée.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_2913_2932.md](PARALLEL_AUDIT_LOTS_2913_2932.md).


## Lots 3013–3032 — Classification des erreurs de synchronisation automatique

- `isRetryableCloudSyncFailure` inspecte maintenant une chaîne limitée de causes d'exception afin de détecter les erreurs réseau encapsulées.
- Les conflits de révision et changements de compte restent non réessayables, même lorsqu'ils sont enveloppés dans une exception d'entrée-sortie.
- Les exceptions réseau reconnues (timeout socket, hôte introuvable, connexion refusée, socket) et les messages transitoires réseau/HTTP 5xx restent réessayables.
- Une `IOException` générique n'est plus considérée automatiquement comme temporaire : les erreurs locales permanentes ne sont plus relancées indéfiniment par WorkManager.
- Tests de régression ajoutés dans `CloudProfileAutoSyncWorkerWiringTest.kt` pour les erreurs réseau encapsulées, les erreurs locales permanentes et les conflits encapsulés. Tests non exécutés dans le cadre de la règle de report des validations globales.
- Aucun profil, capture, compte, session ou donnée Supabase n'a été modifié.


## Groupe 3033–3052 — classification cohérente des conflits cloud encapsulés (16/12/2026)

- **DÉFAUT CORRIGÉ** — le Worker reconnaissait déjà un conflit de révision ou un changement de compte encapsulé comme non réessayable, mais le statut persistant était déterminé uniquement à partir du message de l'exception externe. Un conflit encapsulé pouvait donc être affiché comme une erreur générique au lieu de **CONFLICT**.
- **CORRECTION** — extraction de `isCloudSyncConflict(Throwable)`, avec parcours borné à huit causes. Le résolveur est maintenant partagé par la politique de reprise et par la sélection du statut durable.
- **GARANTIE** — les conflits de révision et changements de compte restent terminaux et sont enregistrés avec l'état `CONFLICT`, même lorsque l'exception métier est enveloppée dans une `IOException`. Les erreurs locales ordinaires ne sont pas classées comme conflits.
- **TEST AJOUTÉ** — `wrappedCloudConflictsKeepTheConflictStatusClassification()` couvre conflit de révision encapsulé, changement de compte encapsulé et erreur locale non conflictuelle.
- **NON EXÉCUTÉ** — test ajouté mais non exécuté ; aucun build, compilation, lint, GitHub Actions ou APK lancé.
- **DONNÉES** — aucune donnée joueur, profil, capture, compte, session ou donnée Supabase modifiée. Aucun protocole réseau ni écriture cloud modifié.
- **BRANCHES** — travail limité à `android/rebuild-from-main` ; `main` laissée intacte.


## Groupe 3053–3072 — classification uniforme des conflits cloud au premier plan (16/12/2026)

- **DÉFAUT CORRIGÉ** — l'enregistrement automatique du profil actif utilisait sa propre détection textuelle des conflits. Elle ne reconnaissait pas les changements de compte et les causes imbriquées de manière identique au Worker des profils secondaires.
- **CORRECTION** — le parcours de sauvegarde au premier plan appelle maintenant le même résolveur borné `isCloudSyncConflict(Throwable)` que le Worker. Les statuts persistés `CONFLICT` sont donc cohérents pour les sauvegardes actives et secondaires.
- **TEST AJOUTÉ** — vérifie que le parcours de sauvegarde du profil actif délègue au résolveur partagé et n'utilise plus l'ancien test local de chaîne. Test écrit mais non exécuté.
- **LIMITES** — le raccordement de l'outbox durable au Worker reste un chantier distinct ; ce groupe ne modifie ni l'ordre des écritures réseau, ni les générations, ni les accusés de réception.
- **NON EXÉCUTÉ** — aucun test, compilation, build, lint, GitHub Actions ou APK lancé.
- **DONNÉES** — aucun profil, capture, compte, session ou contenu Supabase modifié. Travail limité à `android/rebuild-from-main` ; `main` reste intacte.


## Groupe 3073–3092 — conservation des conflits d'écriture concurrente (16/12/2026)

- **RÉGRESSION ÉVITÉE** — lors de l'unification de la classification du profil actif avec celle du Worker, l'ancien parcours reconnaissait aussi le terme `concurrent`. Le résolveur partagé ne le couvrait pas encore ; un conflit d'écriture concurrente aurait pu être classé comme erreur générique.
- **CORRECTION** — `isCloudSyncConflict(Throwable)` reconnaît désormais explicitement `concurrent`, en plus des formulations de conflit et de changement de compte, y compris dans les causes imbriquées (parcours limité à huit niveaux).
- **TEST AJOUTÉ** — conflit concurrent encapsulé : statut de conflit attendu et absence de reprise automatique. Test écrit mais non exécuté.
- **PÉRIMÈTRE** — classification des erreurs uniquement ; aucune modification de requête, compare-and-swap, outbox, profil ou donnée distante.
- **NON EXÉCUTÉ** — aucun test, compilation, build, lint, GitHub Actions ou APK lancé.
- **DONNÉES** — aucune donnée joueur, profil, capture, compte, session ou donnée Supabase modifiée. `main` reste intacte.


## Groupe 3093–3112 — validation stricte des statuts cloud (16/12/2026)

### Lots couverts
- **3093–3096 — parsing du statut** : contrôle du type JSON des champs persistés et cohérence avec les types attendus.
- **3097–3100 — compatibilité** : maintien du message absent comme valeur vide pour les anciens statuts ; aucune migration de données n'est déclenchée par le correctif.
- **3101–3104 — diagnostic** : vérification que les statuts mal formés restent dans les préférences et ne sont pas supprimés silencieusement.
- **3105–3108 — périmètre compte/profil** : relecture des clés account-scoped, de la migration legacy et du rejet d'identifiants étrangers.
- **3109–3112 — synchronisation** : revue statique des interactions Worker/outbox, des générations, de l'accusé durable et des limites de reprise ; aucun raccordement automatique de l'outbox au profil actif n'a été activé.

### Défaut corrigé
- **CORRIGÉ** — `CloudProfileSyncStatusStore.parse()` utilisait `JSONObject.optString()` pour le champ `message`. Cette API convertit aussi des nombres, tableaux et objets JSON en chaînes ; un enregistrement mal formé pouvait donc être accepté comme un statut valide.
- **CORRIGÉ** — si le champ `message` est absent, il reste compatible avec les anciens statuts et devient une chaîne vide. S'il est présent, il doit maintenant être une vraie chaîne JSON ; `null`, nombre, tableau et objet sont rejetés.
- **PROTECTION** — le parseur échoue fermé sans effacer le contenu invalide, afin de préserver les éléments pour diagnostic.

### Tests
- **TEST AJOUTÉ / NON EXÉCUTÉ** — `malformedStatusMessageTypesFailClosedAndRemainAvailableForDiagnosis()` couvre les quatre types invalides et vérifie que les données stockées restent disponibles.
- **NON EXÉCUTÉ** — aucun test, compilation, lint, build, workflow GitHub Actions ou APK n'a été lancé conformément à la consigne de différer la validation globale.

### État et limites
- Le correctif ne modifie aucun profil, statut cloud réel, archive, capture, compte, session, jeton ou donnée Supabase.
- Le comportement de migration legacy et la portée par compte restent inchangés.
- La remise durable de l'autosauvegarde du profil actif à l'outbox demeure un chantier distinct ; elle n'est pas activée par ce groupe.


## Groupe 3113–3132 — classification des erreurs HTTP temporaires (16/12/2026)

### Lots couverts
- **3113–3116 — réponse HTTP du dépôt** : conservation du code HTTP dans les erreurs de lecture de révision et d'écriture CAS du profil cloud.
- **3117–3120 — politique Worker** : reprise des codes temporaires 408, 425, 429 et 5xx ; les codes 4xx permanents restent non réessayables par défaut.
- **3121–3124 — conflits** : les conflits de révision, les mises à jour concurrentes et les changements de compte restent prioritaires et non réessayables, même si l'erreur est encapsulée.
- **3125–3128 — tests de non-régression** : scénarios 408/425/429/503 positifs et 400/409 négatifs ; vérification structurelle des deux chemins HTTP du dépôt.
- **3129–3132 — revue de sûreté** : aucune modification du payload, du CAS, de l'ownership, des sessions ou du stockage ; aucune bascule vers l'outbox.

### Défaut corrigé
- **CORRIGÉ** — syncGameAccountProfile() utilisait extractApiError() sans conserver le code HTTP quand le serveur renvoyait un message métier. Le Worker ne pouvait donc pas toujours reconnaître un 429 ou un autre code temporaire.
- **CORRIGÉ** — les deux appels HTTP de synchronisation (lecture de la révision existante et écriture conditionnelle) préfixent maintenant l'erreur par HTTP <code>.
- **CORRIGÉ** — isRetryableCloudSyncFailure() reconnaît désormais explicitement HTTP 408, 425, 429 et 5xx. Les erreurs 400 et 409 génériques ne sont pas ajoutées à la liste de reprise.
- **PROTECTION** — la classification des conflits est exécutée avant la politique réseau ; un conflit textuel encapsulé reste terminal et ne devient pas réessayable.

### Tests
- **TEST AJOUTÉ / NON EXÉCUTÉ** — cas HTTP 408, 425, 429, 503, 400 et 409 dans retryPolicyRetriesTransientFailuresButNotAccountOrRevisionConflicts().
- **TEST AJOUTÉ / NON EXÉCUTÉ** — profileSyncPreservesHttpStatusForRetryClassification() vérifie que les deux appels HTTP de syncGameAccountProfile() conservent le code et que l'ancien mapping sans code n'est plus utilisé.
- **NON EXÉCUTÉ** — aucun test, compilation, lint, build, GitHub Actions ou APK lancé.

### État et limites
- Aucun profil, archive, capture, compte, session, jeton ou donnée Supabase n'a été modifié.
- Le comportement de compare-and-swap et la classification des conflits ne sont pas assouplis.
- Le raccordement durable de l'outbox au profil actif demeure un chantier distinct et non activé.


## Groupe 3133–3152 — validation stricte de l'identité de lot cloud (16/12/2026)

- **DÉFAUT CORRIGÉ** — `CloudProfileBatchIdentity` acceptait tout identifiant non vide sans espaces périphériques ni caractères de contrôle. Des valeurs non UUID comme `user-a` pouvaient donc être utilisées comme identité de compte par le garde-fou de lot, alors que les autres chemins de session Supabase exigent un UUID.
- **CORRECTION** — le constructeur et `requireSameAccount()` utilisent désormais `isValidSupabaseUserId()`. L'identité de départ et chaque identité active doivent être des UUID Supabase valides et correspondre exactement ; aucune normalisation ni substitution n'est effectuée.
- **TEST AJOUTÉ** — les tests couvrent un même compte, un changement de compte, identifiants absents, espaces, caractères de contrôle, UUID incomplets et caractères non hexadécimaux. Test écrit mais non exécuté.
- **PÉRIMÈTRE** — validation locale de l'identité de lot uniquement ; aucun changement de jeton, session, requête réseau, payload, statut, outbox ou donnée distante.
- **NON EXÉCUTÉ** — aucun test, compilation, lint, build, GitHub Actions ou APK lancé.
- **DONNÉES** — aucun profil, capture, compte, session, jeton ou contenu Supabase modifié ou supprimé. `main` et les branches historiques restent intactes.


## Groupe 3153–3172 — bornes et intégrité des statuts cloud (16/12/2026)

- **3153–3156 — longueur du message** : couverture de la limite maximale de 240 caractères ; la valeur à la limite doit être acceptée et la valeur supérieure refusée avant persistance.
- **3157–3160 — horodatage** : couverture d'un horodatage négatif ; le statut invalide ne doit pas être exposé comme valide ni effacé des préférences.
- **3161–3164 — identité du profil** : couverture des identifiants vides, trop courts, trop longs, avec espaces ou séparateurs interdits ; aucun statut ne doit être écrit.
- **3165–3168 — diagnostic** : vérification que les entrées mal formées restent disponibles dans le stockage local pour analyse.
- **3169–3172 — non-régression** : maintien de l'isolation compte/profil et du comportement existant de migration legacy ; tests ajoutés uniquement, aucune migration exécutée.
- **TESTS AJOUTÉS / NON EXÉCUTÉS** — limites du message, horodatage négatif et identifiants de profil invalides dans CloudProfileSyncStatusStoreTest.kt.
- **PÉRIMÈTRE** — renforcement de la couverture de tests ; aucune modification du code de production, du format de stockage, des statuts réels ou des données distantes.
- **NON EXÉCUTÉ** — aucun test, compilation, lint, build, GitHub Actions ou APK lancé.
- **DONNÉES** — aucune donnée joueur, profil, compte, capture, session, jeton ou donnée Supabase modifiée ou supprimée. main et les branches historiques restent intactes.


## Groupe 3173–3192 — validation stricte des champs texte de l'outbox cloud (16/12/2026)

- **DÉFAUT CORRIGÉ** — la lecture de l'enveloppe JSON du snapshot utilisait `JSONObject.getString()` pour `profileId`, `accountId` et `payloadJson`. Le contrat de stockage exige des chaînes JSON réelles ; la validation doit refuser tout type différent, sans coercition implicite.
- **CORRECTION** — ajout de `getExactString()`, qui vérifie le type de valeur obtenu avec `JSONObject.get()` avant de l'utiliser. Les trois champs texte de l'enveloppe passent désormais par cette validation stricte.
- **TEST AJOUTÉ / NON EXÉCUTÉ** — couverture des nombres, tableaux, objets et booléens injectés dans les champs d'identité ou le champ `payloadJson`. Chaque enveloppe rejetée doit rester présente sur disque pour diagnostic.
- **PÉRIMÈTRE** — lecture et validation locale de l'enveloppe ; aucun changement du format valide, du payload métier, des générations, de l'accusé de réception ou du réseau.
- **NON EXÉCUTÉ** — aucun test, compilation, lint, build, GitHub Actions ou APK lancé.
- **DONNÉES** — aucun profil, archive, capture, compte, session, jeton ou contenu Supabase modifié ou supprimé. `main` et les branches historiques restent intactes.


## Groupe 3193–3212 — validation stricte des champs texte des statuts cloud (16/12/2026)

- **DÉFAUT CORRIGÉ** — le parseur des statuts persistés lisait `profileId`, `accountId` et `state` avec `JSONObject.getString()`, alors que les autres champs texte et numériques sont validés par type exact. Le contrat JSON exige une chaîne réelle pour ces trois propriétés.
- **CORRECTION** — ajout de `getExactString()` et utilisation pour l'identifiant de profil, l'identifiant de compte et l'état du statut. Une valeur d'un autre type fait échouer la lecture sans exposer un faux statut valide.
- **TEST AJOUTÉ / NON EXÉCUTÉ** — nombres, tableaux, objets et booléens injectés dans les champs d'identité ou d'état ; chaque enregistrement invalide doit rester intact dans les préférences pour diagnostic.
- **PÉRIMÈTRE** — lecture locale et validation stricte uniquement. Aucun statut enregistré n'est migré, réécrit ou effacé par ce correctif.
- **NON EXÉCUTÉ** — aucun test, compilation, lint, build, GitHub Actions ou APK lancé.
- **DONNÉES** — aucune donnée joueur, profil, capture, archive, compte, session, jeton ou donnée Supabase modifiée ou supprimée. `main` et les branches historiques restent intactes.

## Groupe 3213–3232 — rejet des propriétés JSON dupliquées dans les enveloppes cloud (16/12/2026)

- **VÉRIFICATION** — les magasins utilisent org.json.JSONObject pour lire les statuts et enveloppes de snapshot. Le parseur rejette les clés dupliquées au lieu de choisir silencieusement la première ou la dernière valeur.
- **TEST AJOUTÉ — statuts** — duplicateStatusJsonPropertiesAreRejectedAndPreserved() injecte deux propriétés state contradictoires ; la lecture doit échouer et le statut brut doit rester dans les préférences.
- **TEST AJOUTÉ — outbox** — duplicateSnapshotEnvelopePropertiesAreRejectedAndPreserved() injecte deux identifiants profileId contradictoires ; la lecture doit échouer et le fichier brut doit rester intact.
- **PÉRIMÈTRE** — couverture de non-régression du parseur JSON local ; aucun code de production ni format de sauvegarde valide modifié.
- **NON EXÉCUTÉ** — tests, compilation, lint, build, GitHub Actions et APK non lancés, conformément à l'ordre de validation convenu.
- **DONNÉES** — uniquement des données synthétiques dans les tests ; aucune sauvegarde réelle, capture, donnée de profil, compte, session ou donnée Supabase modifiée. main reste intacte.



## Groupe 3233–3252 — nettoyage conservateur des archives cloud (16/12/2026)

- **DÉFAUT CORRIGÉ** — le nettoyage des ZIP cloud abandonnés comparait directement lastModified() à la limite de 24 heures. Une valeur indisponible (horodatage égal à zéro) pouvait donc être interprétée comme une archive extrêmement ancienne et entraîner sa suppression.
- **CORRECTION** — l’âge est maintenant considéré comme inconnu lorsque lastModified() est inférieur ou égal à zéro. Dans ce cas, le fichier est conservé. Seules les archives ayant un horodatage positif et strictement antérieur au seuil de 24 heures peuvent être nettoyées.
- **TEST AJOUTÉ / NON EXÉCUTÉ** — cleanupPreservesCloudArchiveWhenModificationTimeIsUnknown() crée un ZIP portant le préfixe exact du générateur, force un horodatage à zéro, puis vérifie que le nettoyage ne le supprime pas.
- **GARANTIES CONSERVÉES** — nettoyage limité au répertoire privé noBackupFilesDir, au préfixe et suffixe des archives cloud générées ; les fichiers récents et les fichiers sans rapport restent préservés. Le verrou BackupStorageCoordinator reste inchangé.
- **PÉRIMÈTRE** — uniquement la décision locale de nettoyage des archives temporaires ; aucun changement du protocole TUS, du contenu ZIP, de la restauration ou des données cloud.
- **NON EXÉCUTÉ** — test ajouté mais non exécuté ; aucun test global, compilation, lint, build, workflow GitHub Actions ou APK lancé.
- **DONNÉES** — aucun profil, archive utilisateur, capture, compte, session, jeton ou contenu Supabase modifié ou supprimé. main reste intacte.


## Groupe 3253–3272 — types inattendus dans les préférences du statut cloud (16/12/2026)

- **DÉFAUT CORRIGÉ** — CloudProfileSyncStatusStore appelait SharedPreferences.getString() directement. Si une valeur de statut avait été enregistrée sous forme d’entier ou de booléen (donnée ancienne/corrompue), Android pouvait lever ClassCastException et interrompre la lecture ou la reprise d’une synchronisation.
- **CORRECTION** — lecture du statut associé au compte et lecture du marqueur SYNCING désormais protégées contre ClassCastException. Le store échoue fermé, ne migre pas une ancienne valeur de type inattendu et ne remplace ni ne supprime la donnée fautive. Une entrée scoped présente mais invalide bloque aussi le repli legacy.
- **TEST AJOUTÉ / NON EXÉCUTÉ** — wrongSharedPreferenceTypesFailClosedWithoutCrashingOrOverwriting() couvre un entier dans la clé par compte, la reprise stale, puis un booléen dans l’ancienne clé de compatibilité ; vérifie absence de crash et conservation exacte des valeurs.
- **PÉRIMÈTRE** — état local de synchronisation uniquement ; aucun changement du payload, des identifiants de compte, de la file outbox ou du protocole réseau.
- **NON EXÉCUTÉ** — aucun test, compilation, lint, build, workflow Actions ou APK lancé.
- **DONNÉES** — aucune donnée utilisateur réelle, archive, capture, compte, session, jeton ou donnée Supabase modifiée ou supprimée. main reste intacte.

## Groupe 3273–3292 — lecture bornée de l'outbox (16/12/2026)

- **CORRIGÉ** — `CloudProfilePendingSnapshotStore.readBoundedText()` ne boucle plus indéfiniment si un flux d'entrée renvoie temporairement `0` pour une lecture en bloc non vide. Le lecteur tente alors une lecture unitaire pour progresser ou détecter la fin du flux.
- **GARDE-FOUS CONSERVÉS** — la limite maximale d'octets reste appliquée, y compris au chemin de lecture unitaire ; le décodage UTF-8 strict continue de rejeter les séquences mal formées.
- **TESTS AJOUTÉS, NON EXÉCUTÉS** — flux qui renvoie zéro sur la première lecture en bloc puis fournit les données ; même scénario avec dépassement de la limite.
- **PORTÉE** — correction défensive du lecteur de snapshot ; aucun fichier de sauvegarde existant, compte, profil, capture, session, jeton ou donnée Supabase n'a été modifié.
- **VALIDATION RESTANTE** — exécuter les tests ciblés et la suite globale uniquement à la fin du chantier, conformément au gel actuel des builds/tests.

## Groupe 3293–3312 — copie des captures dans les archives (16/12/2026)

- **CORRIGÉ** — `copyImageStreamToFile()` gère maintenant un flux qui renvoie zéro octet lors d'une lecture en bloc : lecture unitaire de secours au lieu de boucler sans progression.
- **LIMITE RENFORCÉE** — le contrôle compare la taille reçue à `maxBytes - total` avant addition, évitant aussi un dépassement arithmétique si le helper reçoit une limite proche de `Long.MAX_VALUE`.
- **TESTS AJOUTÉS, NON EXÉCUTÉS** — copie et empreinte SHA-256 correctes après lecture en bloc nulle ; dépassement après lecture de secours rejeté et fichier partiel supprimé.
- **PORTÉE** — uniquement le traitement local des images de sauvegarde ; aucune archive existante, capture utilisateur, profil, compte, session, jeton ou donnée Supabase modifié.
- **VALIDATION RESTANTE** — tests ciblés et validation globale à la fin du chantier ; aucun build ni test exécuté dans ce groupe.


## Groupe 3433–3452 — taille UTF-8 du journal de quarantaine (16/12/2026)

- **DÉFAUT CORRIGÉ** — le contrôle du journal existant utilisait `toByteArray(UTF_8)` avant le contrôle des 256 Kio, créant une copie mémoire complète d'une valeur potentiellement très volumineuse.
- **CORRECTION** — comptage UTF-8 progressif, sans allocation d'une copie encodée, avec arrêt dès dépassement de la limite.
- **PRÉSERVATION** — si le journal est trop grand, il reste intact et la valeur de l'inbox n'est pas retirée.
- **TEST AJOUTÉ** — journal multioctet de 90 000 caractères chinois (270 000 octets UTF-8), refusé sans mutation des deux clés. Test écrit mais non exécuté.
- **PÉRIMÈTRE** — contrôle local du journal de quarantaine ; aucun transfert cloud ou traitement OCR modifié.
- **NON EXÉCUTÉ** — tests, compilation, build, lint, GitHub Actions et APK non lancés.
- **DONNÉES** — aucune capture réelle, file utilisateur, profil, compte, session ou donnée Supabase modifiée ou supprimée ; `main` reste intacte.

Rapport détaillé : [PARALLEL_AUDIT_LOTS_3433_3452.md](PARALLEL_AUDIT_LOTS_3433_3452.md).


## Groupe 3533–3552 — bornage préalable des métadonnées de taille cloud (16/12/2026)

- **DÉFAUT CORRIGÉ** — `parseCloudProfileArchiveSize()` vérifiait que la métadonnée distante était composée de chiffres, puis tentait sa conversion numérique. La valeur n'était bornée qu'après le parcours de la chaîne par l'expression régulière.
- **CORRECTION** — rejet immédiat des chaînes de plus de 9 chiffres, avant l'expression régulière et la conversion. La plus grande archive autorisée (160 Mio) s'écrit sur 9 chiffres (`167772160`). La borne métier de 1 à 160 Mio reste appliquée après conversion.
- **TEST AJOUTÉ / NON EXÉCUTÉ** — `excessivelyLongCloudArchiveSizeMetadataIsRejectedBeforeNumericParsing` soumet une chaîne numérique de 100 000 caractères et vérifie son rejet.
- **PÉRIMÈTRE** — parsing local des métadonnées de taille de l'historique ZIP cloud. Aucun format valide dans la limite, transfert TUS, archive, compte ou donnée distante n'est modifié.
- **COMMITS** — source `c0051c4f67e855e92d1500387bc4ce402f7ac46d` ; test `33ad155ecd1ae0bc474904c2dfa914ead59e76c6`.
- **VALIDATION DIFFÉRÉE** — test ajouté mais non exécuté ; aucun test global, compilation, lint, build, APK ou workflow Actions lancé. `main` reste intacte.


## Groupe 3553–3572 — monotonie des horodatages de reprise cloud (22/12/2026)

- **DÉFAUT CORRIGÉ** — les chemins de récupération des statuts SYNCING et QUEUED réécrivaient directement updatedAtMs depuis l'horloge système. En cas de recul de l'horloge, cette transition pouvait produire un horodatage inférieur à celui du statut remplacé.
- **CORRECTION** — les deux chemins passent maintenant par le writer commun, qui garantit un horodatage strictement supérieur au précédent (sauf saturation théorique de Long.MAX_VALUE) et conserve la dernière révision cloud acquittée.
- **TESTS AJOUTÉS / NON EXÉCUTÉS** — récupération SYNCING et QUEUED avec horloge reculant de 500 à 1 ; chaque transition doit créer un marqueur QUEUED plus récent.
- **PORTÉE** — statuts locaux de synchronisation, sans changement du payload, des données de profil ou de la révision distante.
- **COMMITS** — source d4943cf7229fe427f4a851689163635c9d9dcc60 ; tests 0cce2b295ccb16fcbe8586b07db394c0cf15a7ae.
- **VALIDATION RESTANTE** — tests ciblés et suite globale non exécutés ; aucune compilation, lint, build, exécution GitHub Actions ou APK. main non modifiée.


## Groupe 3173–3180 — cycle de vie des profils et reprise cloud (22/12/2026)

- **AUDIT DU PARCOURS PROFIL** — l’interface actuelle expose le changement de profil et la création d’un profil secondaire. Aucun parcours de suppression de profil joueur n’a été trouvé dans `LandsOfJailApp.kt` ni dans les écrans de gestion examinés. Il n’existe donc pas de suppression utilisateur à raccorder au nettoyage cloud dans cette version ; ne pas inventer une API de suppression ni effacer les données d’un compte distant par anticipation.
- **REPRISE WORKER CONFIRMÉE** — `CloudProfileAutoSyncWorker` répare un état `SYNCING` abandonné depuis au moins 15 minutes avant de relire le statut et de préparer un nouvel envoi. Cette reprise fonctionne au démarrage du Worker et ne dépend pas de l’ouverture de l’écran de sauvegarde. Le test statique `workerRecoversAbandonedSyncingClaimsWithoutOpeningBackupScreen` existe déjà.
- **STATUTS PAR COMPTE** — `CloudProfileSyncStatusStore.clear(profileId, accountId)` supprime uniquement la clé du couple profil/compte ; aucune suppression globale ni effacement au changement de compte n’a été ajouté. La conservation des statuts lors de la déconnexion reste volontaire pour permettre une reprise lors d’une reconnexion au même compte.
- **POINT DE VIGILANCE** — le futur ajout d’une vraie suppression locale devra être une opération atomique sous `BackupStorageCoordinator.withExclusive` : retirer le profil de `player_profiles_v1`, invalider les autosauvegardes en attente, supprimer ses données de progression et ses files/captures associées selon leurs règles de rétention, puis traiter séparément les statuts/outbox cloud pour chaque compte propriétaire. Aucune suppression distante implicite ne devra être déclenchée.
- **PÉRIMÈTRE** — audit statique uniquement et documentation. Aucun code de production, profil, archive, capture, statut cloud réel, compte, session, jeton ou donnée Supabase modifié. Aucun test, build, lint, workflow Actions ou APK exécuté. `main` reste inchangée.

## Groupe 3181–3188 — isolation de la boîte de réception des captures en rétention (22/12/2026)

- **DÉFAUT CORRIGÉ** — `AnalysisImageRetentionWorker` transmettait à `OrphanedCaptureSourceCleanup` les préférences `capture_analysis_queue_v1`, alors que les captures d’écran partagées en attente sont conservées dans `pending_shared_screenshot_inbox_v1`. Le nettoyage pouvait donc ne pas voir certaines références encore actives.
- **CORRECTION** — le Worker ouvre désormais explicitement `pending_shared_screenshot_inbox_v1` et transmet ce magasin dédié au nettoyage des sources de capture. Les files d’analyse continuent d’être utilisées pour les images d’analyse.
- **TEST AJOUTÉ / NON EXÉCUTÉ** — `retentionWorkerProtectsPendingCapturesUsingTheDedicatedInboxPreferences` vérifie le nom exact du magasin et l’argument passé au nettoyage.
- **PÉRIMÈTRE** — raccordement local du Worker de rétention et test de câblage ; aucune modification du format des captures, des profils, des comptes ou du cloud.
- **DONNÉES** — aucune capture réelle, file, profil, compte, session, jeton ou donnée Supabase modifié ou supprimé. Aucun test, build, lint, workflow Actions ou APK exécuté. `main` reste inchangée.


## Groupe 3189–3196 — correction du rapprochement des ressources OCR (22/12/2026)

- **DÉFAUT CORRIGÉ** — `supplementScreenshotAnalysis` construisait la liste fusionnée `resources` via `mergeScreenshotResourceRecords`, mais le retour de `ScreenshotAnalysis.copy` référençait `resourcesByKey`, variable locale à une autre fonction. Cette référence non résolue empêchait la compilation Kotlin.
- **CORRECTION** — le champ `ressources` réutilise maintenant directement la liste `resources` déjà fusionnée. Les règles de priorité serveur/OCR, de détection des valeurs contradictoires et de conservation des libellés restent inchangées.
- **TEST AJOUTÉ / NON EXÉCUTÉ** — `supplementReturnsMergedResourceListFromCanonicalMerge` vérifie que le résultat contient les ressources canoniques attendues, conserve la valeur serveur confirmée et ajoute une ressource locale manquante.
- **PÉRIMÈTRE** — une référence de variable corrigée et un test ciblé ; aucune modification des données de profil, des captures, des comptes ou du cloud.
- **VALIDATION** — correction statique confirmée dans le code source. Aucun test, build, lint, workflow Actions ou APK exécuté dans ce lot. `main` reste inchangée.


## Groupe 3197–3204 — audit de séparation des stocks « sac » et « général » (22/12/2026)

- **COMPORTEMENT CONFIRMÉ** — `LandsOfJailOcrParser.parseLocalOcrText` garde une seule occurrence par ressource via `seenResKeys`. Si le même libellé apparaît deux fois dans une capture, la deuxième quantité est ignorée.
- **DEUXIÈME FILTRE** — `ResourcesScreen` regroupe aussi les lignes par identité canonique (`canonicalScreenshotResourceIdentity`) avant affichage. Ajouter seulement une deuxième ligne au parseur ne suffirait donc pas : elle serait encore fusionnée dans l’interface.
- **RISQUE ÉVITÉ** — retirer ces deux dédoublonnages sans distinguer les zones mélangerait le stock du sac et la quantité générale. Les calculateurs et le Coach pourraient alors recevoir une quantité ambiguë.
- **CONCEPTION À IMPLÉMENTER** — ajouter deux champs indépendants et rétrocompatibles à `ResourceRecord` (quantité générale et quantité du sac), avec leurs valeurs numériques et états d’incertitude séparés ; classifier chaque observation OCR par zone avant fusion ; préserver ces champs dans JSON/ZIP, sauvegarde cloud, restauration, changement de profil et calculs ; afficher deux valeurs clairement libellées dans l’inventaire et traduire les libellés dans les sept langues de l’application.
- **DÉCISION DE SÉCURITÉ** — aucune duplication artificielle d’une quantité, aucune sélection arbitraire de la première ou dernière valeur, et aucun changement de calcul tant que la zone n’est pas identifiée de manière fiable.
- **PÉRIMÈTRE** — audit statique et documentation uniquement. Aucun format de profil, valeur OCR, capture, compte, donnée cloud ou écran modifié dans ce lot. Aucun test, build, lint, workflow Actions ou APK exécuté. `main` reste inchangée.


## Groupe 3205–3212 — audit du modèle de stock avant séparation sac / général (22/12/2026)

- Vérification du modèle partagé : `ResourceRecord` ne contient qu'un seul couple quantité texte / quantité numérique, sans identifiant de zone ni provenance « sac » ou « général ».
- Le parseur OCR local utilise `seenResKeys` par libellé et ignore donc les occurrences suivantes d'une même ressource dans la capture. Ce comportement empêche de conserver deux quantités distinctes si les deux zones sont lues dans une même capture.
- Le profil de progression utilise également une clé unique `progression:stock:<ressource canonique>` pour les observations de stock. Ajouter deux champs à l'écran sans adapter cette clé ferait encore converger les deux valeurs dans les calculateurs et l'historique de provenance.
- Les tests OCR multilingues actuels vérifient six ressources distinctes, mais ne couvrent pas deux occurrences de la même ressource dans deux zones visuelles. Les tests de quantité vérifient la validation numérique, pas l'identité de zone.
- La sauvegarde des profils et les archives ZIP sérialisent les profils complets. Une évolution du modèle devra conserver les valeurs historiques à un seul stock, sans attribuer rétroactivement une zone qui n'est pas connue.
- Décision de sûreté : pas de duplication ni de réinterprétation automatique des quantités existantes. La correction fonctionnelle doit introduire une identité explicite de zone dans les observations, les clés de calcul, les fusions OCR et les écrans, puis ajouter des tests de compatibilité des profils et archives avant toute migration.
- Aucun code fonctionnel modifié dans ce groupe : l'audit confirme que la séparation exige une évolution coordonnée du modèle et des clés de provenance, pas un simple changement de rendu.
- Validation : inspection statique des modèles, du parseur, des tests OCR/quantité et du format de profil. Aucun Gradle test/build/lint, émulateur, workflow Actions ou APK n'a été exécuté dans ce groupe.


## Groupe 3213–3220 — audit des fusions OCR, calculateurs et compatibilité des profils (22/12/2026)

- Confirmation du point de perte en aval : `recordResourceCaptureBatch` regroupe les lignes par identifiant canonique de ressource, sans zone. Si plusieurs quantités différentes sont présentes, aucune observation de calculateur n'est créée pour cette ressource ; les lignes sont ensuite fusionnées dans `resourceStocks` par `mergeProgressionStocks`, qui ne conserve qu'une ligne canonique et marque un conflit de valeurs confirmées comme non confirmé.
- Si plusieurs lignes ont la même quantité, elles convergent également vers un seul stock. Ce mécanisme est prudent pour éviter de choisir arbitrairement une valeur, mais il ne peut pas représenter deux stocks indépendants.
- `ResourcesScreen` effectue une seconde fusion visuelle par identité canonique et utilise cette identité comme clé Compose. Deux occurrences distinctes d'une ressource ne peuvent donc pas être affichées séparément dans l'état actuel.
- Les calculateurs et l'historique de provenance partagent actuellement `progression:stock:<id canonique>`. La future identité de zone devra être incluse dans toutes les lectures/écritures, la migration des anciennes clés et les exports de stocks, sans réaffecter les anciennes valeurs à une zone inconnue.
- Compatibilité identifiée : `ProgressionProfileCodec` accepte actuellement les schémas 1 et 2, migre le schéma 1 vers 2 et rejette les autres versions. Il utilise `ignoreUnknownKeys=true` et les nouveaux champs sérialisés devront avoir des valeurs par défaut pour que les anciennes données restent lisibles. Le profil de progression est également inclus dans l'enveloppe cloud et dans les préférences locales exportées/importées par l'archive ZIP ; les limites et validateurs doivent rester cohérents.
- Le conteneur cloud est actuellement version 1 et l'archive ZIP possède son propre manifeste versionné. La séparation peut être ajoutée au profil avec compatibilité additive, mais toute modification de structure/identité doit être couverte par tests de décodage ancien, round-trip local, export/import ZIP et round-trip cloud avant d'être activée.
- Plan de mise en œuvre validé par cet audit : (1) introduire une enum de zone avec une valeur LEGACY_UNKNOWN, (2) ajouter les quantités « général » et « sac » avec provenance/état indépendant, (3) définir des clés de calcul distinctes par zone, (4) router OCR par zone seulement lorsque les libellés/boîtes permettent une attribution fiable, (5) afficher deux lignes distinctes et garder l'ambiguïté inconnue plutôt que l'inventer, (6) couvrir les migrations et les sauvegardes.
- Aucun code fonctionnel modifié dans ce groupe. Inspection statique ciblée des fusions, du rendu, des calculateurs, du codec, du cloud et du ZIP. Aucun Gradle test/build/lint, émulateur, workflow Actions ou APK exécuté.


## Groupe 3221–3228 — fréquence du nettoyage de rétention des captures (22/12/2026)

- **CONSTAT** — les suppressions ciblent bien les fichiers et références âgés de plus de 48 heures, mais le travail périodique était planifié toutes les 12 heures. Une capture devenue éligible juste après un passage pouvait donc rester jusqu'à près de 60 heures, même lorsque WorkManager fonctionnait normalement.
- **CORRECTION** — fréquence du travail unique portée à une heure. Le nom unique et la politique `ExistingPeriodicWorkPolicy.UPDATE` sont conservés : lors de la prochaine planification, WorkManager met à jour le travail périodique existant au lieu de créer un doublon.
- **PORTÉE** — le seuil de rétention reste strictement à 48 heures pour les captures sources, les fichiers temporaires et les images d'analyse ; seules les données image expirées sont purgées, le texte OCR et les autres données de profil restent préservés.
- **LIMITE** — WorkManager est opportuniste : Doze, restrictions système, arrêt forcé de l'application ou indisponibilité du processus peuvent retarder l'exécution. L'intervalle d'une heure réduit le retard nominal mais ne garantit pas une suppression à la minute exacte des 48 heures.
- **VALIDATION** — modification statique du paramètre de périodicité uniquement. Aucun test Gradle, build, lint, émulateur, workflow Actions ou APK exécuté dans ce groupe. `main` reste inchangée.


## Groupe 3229–3236 — vérification du raccordement des captures MediaProjection (22/12/2026)

- **RECTIFICATION DE L'AUDIT PRÉCÉDENT** — la conclusion initiale annonçant un décalage entre deux fichiers de préférences était erronée. La relecture du code producteur montre que `GameForegroundMonitorService` écrit les clés `pending_screen_captures_<profileId>` et `pending_screen_capture_<profileId>` dans `capture_analysis_queue_v1`.
- **ÉTAT RÉEL DU WORKER** — `AnalysisImageRetentionWorker` lit ce même fichier `capture_analysis_queue_v1` et transmet cet objet `queues` à `OrphanedCaptureSourceCleanup.deleteAbandoned`. Le producteur et le nettoyeur utilisent donc bien le même stockage ; aucune correction fonctionnelle de ce raccordement n'est justifiée.
- **GARDE EXISTANTE** — `OrphanedCaptureSourceCleanupTest.contextCleanupPreservesOldCaptureReferencedByPendingInbox` couvre la conservation d'un fichier ancien référencé par la file. Le test de câblage du worker doit rester cohérent avec le nom de préférence réellement utilisé par le producteur.
- **ACTION CORRECTIVE** — cette section remplace le constat erroné de la version précédente. Ne pas appliquer de migration vers `pending_shared_screenshot_inbox_v1` : cette préférence concerne le partage externe et ne doit pas remplacer la file MediaProjection du jeu.
- **VALIDATION** — inspection statique des chemins producteur, worker et test de nettoyage. Aucun test Gradle, build, lint, émulateur, workflow Actions ou APK exécuté dans ce groupe. `main` reste inchangée.


## Groupe 3237–3244 — audit de rétention des images pendant l'export et la restauration ZIP (22/12/2026)

- **EXPORT** — avant création de l'archive, `withoutExpiredBackupAnalysisImages` vide les références d'image dont `analyzedAtIso` est antérieur à la limite de 48 heures. Les données OCR et les autres champs d'analyse restent dans le profil exporté.
- **IMPORT** — l'archive est d'abord validée (manifeste, références et intégrité des entrées), puis la même règle de rétention est appliquée au profil décodé avant de publier les fichiers restaurés. Les anciennes archives hors ligne ne peuvent donc pas réintroduire une image expirée.
- **PUBLICATION** — seules les entrées référencées par les profils retenus sont copiées vers le dossier privé de restauration. Une référence non vide sans fichier restauré correspondant provoque l'annulation de l'import ; le profil ne reçoit pas une URI morte.
- **HORODATAGE INCONNU** — la politique conserve prudemment les images dont la date est absente ou illisible. Cela évite une suppression irréversible fondée sur une date non fiable ; ces cas restent à surveiller séparément.
- **COUVERTURE** — les tests vérifient la frontière exacte des 48 heures et le retrait des références expirées par le helper. L'audit statique n'a pas confirmé de défaut fonctionnel dans le chemin ZIP examiné ; un test d'intégration dédié à l'import d'une archive contenant une image expirée serait un renforcement utile.
- **VALIDATION** — inspection statique de `PlayerProfileBackupArchive.kt` et de `PlayerProfileBackupArchiveTest.kt`. Aucun test Gradle, build, lint, émulateur, workflow Actions ou APK exécuté dans ce groupe. `main` reste inchangée.


## Groupe 3245–3252 — test d'intégration ZIP pour image expirée après export (22/12/2026)

- **SCÉNARIO** — création d'un profil avec une capture récente, export réel en ZIP, puis modification du seul horodatage `analyzedAtIso` dans `profiles.json` pour simuler une capture devenue âgée de 49 heures avant import.
- **INTÉGRITÉ DU SCÉNARIO** — le test recalcule SHA-256 de `profiles.json` et met à jour le checksum du manifeste. L'archive reste donc cohérente et passe les validations d'intégrité ; le test atteint réellement la logique de rétention de l'import.
- **RÉSULTAT ATTENDU** — l'import restaure le profil et son texte OCR, ne restaure aucune image (rapport `images = 0`) et vide uniquement `imageUriString` pour l'analyse expirée.
- **COUVERTURE** — nouveau test `zipImportDoesNotRestoreImageWhoseAnalysisExpiredAfterExport` dans `PlayerProfileBackupArchiveTest.kt`. Le test est ajouté mais n'a pas encore été exécuté ; aucun résultat de compilation ne doit être déduit de sa présence.
- **VALIDATION** — inspection statique du test et du chemin réel d'import. Aucun Gradle test/build/lint, émulateur, workflow Actions ou APK exécuté dans ce groupe. `main` reste inchangée.


## Groupe 3253–3260 — correction des fixtures OCR chinois (22/12/2026)

- Deux tests de régression des ressources chinoises utilisaient les caractères littéraux `\\n` dans leurs chaînes Kotlin au lieu du séparateur de ligne `\n`.
- Le parseur parcourt le texte ligne par ligne : ces fixtures ne représentaient donc pas six lignes indépendantes et ne validaient pas correctement le scénario annoncé.
- Correction des deux chaînes de test pour employer de vrais séparateurs de ligne Kotlin. Aucun changement du parseur ni de la logique de production.
- Fichier : `android/app/src/test/java/com/landsofjail/assistant/ocr/MultilingualResourceOcrRegressionTest.kt`.
- Vérification statique du diff uniquement. Les tests Gradle, compilation, lint, émulateur, Actions et APK restent à exécuter.
- Cette correction améliore la confiance dans la couverture OCR chinoise ; elle ne résout pas encore la détection de deux zones de stock distinctes (sac / stock général), qui reste un chantier séparé.
