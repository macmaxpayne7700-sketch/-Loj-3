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
- **À FAIRE** — le téléchargement vérifie le SHA-256 mais ne compare pas explicitement le nombre d'octets téléchargés à `CloudProfileArchiveInfo.sizeBytes`. Le hash protège l'intégrité, mais la cohérence des métadonnées de taille n'est pas vérifiée.
- **À FAIRE** — le parcours cloud de restauration complète doit être testé avec une archive réelle, un compte de test et des données préexistantes sur la tablette ; aucun test appareil n'est revendiqué.
- **À FAIRE** — comparer explicitement les catégories ZIP (profils, profil actif, progression, routines, plannings, images, captures, métadonnées) avec le besoin de transfert et vérifier le comportement de restauration pour chacune.
- **À FAIRE** — réduire le pic mémoire de l'export/import ZIP : les images et entrées décompressées sont encore conservées en `ByteArray` en mémoire ; un staging disque et un hash en flux sont nécessaires.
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


## Lot 50 — audit détaillé du pic mémoire ZIP (14/12/2026)

### Vérifications directes du code
- **AUDITÉ — NON MODIFIÉ** `exportToUriLocked()`: chaque URI source est lue par `readImage()` dans un `ByteArray`; les images uniques restent référencées dans `imageBytes` pendant la préparation de l'archive.
- **CONFIRMÉ** Après sérialisation des profils (plafond 16 Mio), le code construit `entries: LinkedHashMap<String, ByteArray>` et y place les mêmes tableaux d'images. Il n'y a pas une seconde copie complète à cet endroit, mais toutes les images uniques restent vivantes en mémoire jusqu'à leur écriture ZIP.
- **AUDITÉ — NON MODIFIÉ** `readArchive()` copie d'abord le ZIP source dans `loj-import-check-*.zip`, valide le conteneur avec `ZipFile`, puis relit les entrées via `ZipInputStream` et accumule chaque entrée dans un `ByteArrayOutputStream`. La map retournée conserve les tableaux décompressés ensemble.
- **CONFIRMÉ** `importFromInputLocked()` calcule ensuite les checksums sur ces tableaux, valide le JSON métier et les références d'images, puis réécrit les images dans des fichiers temporaires durables. Le ZIP intermédiaire est supprimé par `readArchive()` avant ces validations métier et la restauration.
- **GARANTIES À PRÉSERVER** contrôle central/local des entrées, rejet des chemins dangereux/doublons, limites par entrée et globales, SHA-256 du manifeste et des images, validation intégrale avant modification des préférences, fsync/rename des images et rollback des préférences/fichiers.

### Plan de refactorisation sûr — non encore implémenté
1. Export : créer un répertoire temporaire privé propre à l'opération ; copier chaque image source en flux vers un fichier de staging tout en bornant 32 Mio et en calculant SHA-256 ; dédupliquer par digest ; ne conserver en mémoire que les correspondances URI→nom/digest et les métadonnées JSON.
2. Export ZIP : écrire les entrées images depuis les fichiers de staging en flux ; conserver uniquement `profiles.json` et `manifest.json` en mémoire dans leurs limites ; fermer/valider le ZIP avant de retourner le rapport ; nettoyer le staging dans `finally` sans supprimer la destination choisie.
3. Import : conserver le ZIP source privé jusqu'à la fin de la validation métier ; extraire les images directement vers un staging privé avec compteur, limite, digest et nom stricts ; garder uniquement manifeste et JSON profils en mémoire ; comparer toujours la liste des entrées locales au répertoire central.
4. Import : valider toutes les références d'images et les données métier avant toute écriture SharedPreferences ; ensuite promouvoir les images validées par renommage durable, puis effectuer le commit des préférences ; conserver la logique actuelle de rollback et le traitement de l'annulation.
5. Nettoyage : distinguer les fichiers de staging d'une restauration en cours des fichiers orphelins ; supprimer les temporaires de l'opération dans `finally` et prévoir un nettoyage de reprise après arrêt brutal sans toucher aux images référencées.
6. Tests à écrire avant validation finale : dépassement de limite pendant copie, disque plein/écriture interrompue, digest erroné, doublons d'images, archive locale/centrale divergente, annulation coroutine, rollback et nettoyage après arrêt simulé.

### État et décision
- **FAIT** — audit ciblé du code d'export, d'import et des tests Robolectric existants.
- **À FAIRE** — implémenter le staging disque et le hash en flux ; aucun code applicatif modifié dans ce lot.
- **NON EXÉCUTÉ** — aucun test, build, APK, workflow Actions ou transfert appareil ; aucun compte, profil, secret ou fichier source supprimé.
- **Décision** — ne pas réduire les limites arbitrairement et ne pas simplifier les contrôles ZIP ; déplacer les octets volumineux sur disque tout en conservant la validation avant commit.

### Rectification de suivi Lot 48/49
Le point Lot 48 qui indiquait que la concordance taille annoncée/taille téléchargée restait à faire est historique et a été corrigé au Lot 49 (commits `2dda8fb` et `b08f4b1`). Il ne constitue plus une tâche ouverte.



## Lot 51 — validation du payload cloud par profil (14/12/2026)

- **AUDITÉ** `CloudPlayerProfileBackupCard` : avant envoi, snapshot pris sous `BackupStorageCoordinator`; chaque profil doit avoir un ID valide et unique, un nom de 1 à 32 caractères et un ownership explicitement rattaché au compte. Le validateur borne collections et progression, puis l'enveloppe JSON est plafonnée à 750 000 octets avant le premier envoi.
- **AUDITÉ** Restauration : JSON distant plafonné à 750 000 octets avant décodage ; `profileId` et `profileName` contrôlés ; validateur profil/progression appelé ; ID interne comparé à l'ID de ligne cloud et `progressionProfile.profileId` doit correspondre au profil. Les URI d'images sont effacées et les routines partagées sont explicitement exclues de ce chemin ciblé.
- **CONFIRMÉ** `CloudGameAccountProfilePayload` exige la version 1 et vérifie l'égalité des identifiants profil/progression. `decodeCloudGameAccountProfilePayload()` ne traite un objet portant un marqueur d'enveloppe (`version`, `playerProfile` ou `progressionProfile`) que comme enveloppe ; un marqueur mal formé ou une version future ne doit pas être interprété comme un ancien profil brut.
- **FAIT** Ajout de deux tests de non-régression dans `CloudGameAccountProfilePayloadTest.kt` : version 2 rejetée ; marqueur d'enveloppe mal formé non rétrogradé en profil historique.
- **NON EXÉCUTÉ** Tests non lancés, aucun build/APK/Actions. Aucun code de production, donnée joueur, compte, sauvegarde ou secret modifié/supprimé.
- **Limite restante** : ces tests verrouillent un comportement déjà présent ; ils ne prouvent pas encore l'intégralité des champs de tous les modèles ni la restauration réelle. Les tests restent réservés au lot K.
