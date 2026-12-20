# Lots 60–63 — audit parallèle identité, transfert et OCR

Date : 14/12/2026
Branche : `android/rebuild-from-main`
Périmètre : lecture ciblée des sources Android. Aucun test, build, workflow Actions, APK ou transfert réel lancé.

## Lot 60 — identité du compte pendant l'adoption locale (P0/P2)
**AUDITÉ — RISQUE À CORRIGER, NON MODIFIÉ.**
- `ProfileOwnershipAdoption.adoptAfterVerifiedBackup()` prend un instantané de l'identité via le callback `currentUserId()`, puis vérifie l'archive et le profil, calcule le fingerprint et écrit le marqueur d'appartenance.
- L'opération est protégée par `BackupStorageCoordinator.withExclusive`, ce qui sérialise les modifications de profils et les sauvegardes locales.
- La session Supabase, elle, est protégée par un autre verrou (`sessionRefreshMutex`) exposé via `withSessionLock()`. Le chemin d'adoption audité ne prend pas ce verrou. Le commentaire du helper promet une protection contre un changement de session pendant le sélecteur de document, mais le verrou local ne bloque pas un sign-out/sign-in concurrent.
- **Risque précis :** la session peut changer après la lecture de `currentUserId()` et avant le commit du marqueur ; le profil local pourrait alors être attribué à l'ancien compte après un changement de compte concurrent.
- **Correction proposée :** entourer la lecture de session, la vérification d'approbation et le commit du marqueur par `SupabaseAuthRepository.withSessionLock`, en respectant l'ordre de verrous partout (session puis stockage, ou ordre unique documenté) et sans I/O réseau sous verrou. Ajouter tests de concurrence sign-out/sign-in pendant adoption, annulation et commit refusé.
- **Statut :** À FAIRE. Aucun code modifié.

## Lot 61 — sauvegarde cloud multi-profils et changement de compte
**AUDITÉ — GARDE-FOUS PRÉSENTS, TESTS NON EXÉCUTÉS.**
- `CloudProfileBatchIdentity` fixe le `user_id` au début du lot ; chaque upload et la relecture finale vérifient le même compte via `expectedUserId`.
- `syncGameAccountProfile()` rafraîchit la session avant écriture et refuse une identité différente. La session locale est chiffrée AES/GCM avec Android Keystore ; sign-out efface durablement les valeurs locales avec `commit()`.
- Le snapshot local multi-profils/progression est pris sous `BackupStorageCoordinator` avant les écritures distantes. L'envoi multi-profils reste séquentiel et non transactionnel : un échec peut laisser un préfixe de profils synchronisés, mais l'interface rapporte le nombre réussi et une reprise met à jour les mêmes identifiants.
- **À TESTER :** bascule de compte pendant snapshot, pendant upload du profil 1 puis entre profils, session expirée/refresh, arrêt forcé après écriture partielle, reprise idempotente et compte cloud différent. Ne pas supprimer de lignes cloud en cas d'échec.
- **Statut :** AUDITÉ, NON MODIFIÉ ; tests à réserver au lot K.

## Lot 62 — périmètre exact des données exportées
**AUDITÉ — LIMITES DOCUMENTÉES.**
- L'archive ZIP exporte les profils sauvegardés, profil actif, journal Gorilla, progression locale et images des analyses référencées ; elle n'exporte volontairement pas la session Supabase, les jetons, les clés ni les préférences étrangères au jeu.
- La sauvegarde cloud par profil ne transporte pas les images de captures ni les routines partagées ; l'écran l'indique et renvoie vers l'export ZIP pour ces éléments.
- Le registre local `player_profile_ownership_v1` n'est pas dans l'archive. C'est une frontière de sécurité à conserver : ne jamais transférer automatiquement une attribution de compte d'un appareil à l'autre. Après import ZIP, l'adoption vers un compte doit rester une opération explicite, précédée d'une sauvegarde vérifiée.
- **À FAIRE :** matrice de parité ZIP/cloud champ par champ et vérification sur téléphone/tablette ; décider séparément du transfert des routines/plannings et de la provenance des marqueurs locaux.
- **Statut :** AUDITÉ, NON MODIFIÉ ; validation appareil à faire.

## Lot 63 — OCR local multilingue et robot
**AUDITÉ — CAPACITÉS PARTIELLES CONFIRMÉES.**
- `LandsOfJailOcrParser.recognizeBitmap()` utilise ML Kit latin par défaut, moteurs spécialisés chinois/japonais/coréen et Tesseract hors ligne en complément pour RU.
- JA/KO/ZH sont donc reconnus par des moteurs spécialisés même si JA/KO ne sont pas encore des langues actives du sélecteur UI. Ne pas confondre prise en charge du moteur OCR et localisation complète de l'application.
- `parseLocalOcrText()` produit puissance, ressources et héros connus ; le modèle `LocalOcrExtraction` ne comporte pas de collection robots. Le fallback local ne peut donc pas construire les fiches robot ; le chemin visuel serveur reste distinct.
- **À FAIRE :** ajouter un résultat robot structuré au parseur local avec association prudente des libellés, champs incertains explicites, aucun transfert de niveau depuis une ligne voisine ; relier ensuite à la revue existante. Valider sur corpus annoté FR/EN/DE/TR/RU/ZH/IT/JA/KO.
- **Statut :** AUDITÉ, NON MODIFIÉ ; extracteur local à développer, corpus et tests à faire.

## Fichiers inspectés
- `BackupStorageCoordinator.kt`
- `ProfileOwnershipAdoption.kt`
- `ProfileOwnershipRegistry.kt`
- `ProfileOwnershipStore.kt`
- `CloudProfileBatchIdentity.kt`
- `SupabaseAuthRepository.kt`
- `CloudPlayerProfileBackupCard.kt`
- `PlayerProfileBackupArchive.kt`
- `CloudGameAccountProfilePayload.kt`
- `LandsOfJailOcrParser.kt`
- `AllianceModels.kt`

## Bilan
- **FAIT :** quatre audits ciblés consignés.
- **À FAIRE :** verrouiller l'identité pendant adoption ; tests de concurrence cloud ; matrice de parité ZIP/cloud ; parseur robot local et corpus OCR.
- **NON EXÉCUTÉ :** aucun test, build, APK, Actions, déploiement Supabase ou transfert réel.
- **NON MODIFIÉ :** aucune donnée joueur, archive, compte, secret, schéma Supabase ou branche historique.
- Lots K (tests finaux) et N (APK final) restent réservés.
