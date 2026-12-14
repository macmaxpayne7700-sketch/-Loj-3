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
