# Lots 513 à 517 — sauvegardes, captures et restauration

Branche : `android/rebuild-from-main`
Base : `19dd5c8925e39c1d486b1393826fc22435d82245`

## Lot 513 — preuve de présence de l'archive cloud

**CORRIGÉ + TESTS ÉCRITS (NON EXÉCUTÉS)**

- Extraction de la comparaison chemin + SHA-256 dans le prédicat pur `isCloudArchiveHistoryVerified`.
- Le bouton de sauvegarde ZIP utilise désormais ce prédicat : un même hash sur un autre chemin, ou le même chemin avec un autre hash, ne valide pas la présence de l'objet.
- Nouveau fichier `CloudArchiveHistoryVerificationTest.kt` : cas positif exact, mauvais hash, mauvais chemin et historique vide.
- Les tests sont écrits mais non exécutés.

Commits :
- `6777e7ee` — prédicat isolé dans `SupabaseAuthRepository.kt`.
- `f09e49bf` — utilisation par l'interface.
- `0c53e16f` — import explicite du prédicat.
- `0e6fb7bb` — tests unitaires ajoutés.

## Lot 514 — captures non terminées avant export ZIP

**AUDITÉ — PROTECTIONS PRÉSENTES**

- `hasUnresolvedCaptureBackupState` examine les files d'analyse de tous les profils, pas seulement le profil actif.
- Les états autres que `done` et `skipped`, les valeurs mal formées et les quarantaines bloquent l'export.
- Les inbox de captures MediaProjection et de partage Android sont également contrôlées ; les valeurs corrompues/quarantainées bloquent.
- L'écran vérifie les états avant d'ouvrir l'export SAF, à son retour, puis sous le verrou de stockage avant de produire le ZIP.
- L'import ZIP revérifie l'absence de captures non résolues avant de remplacer les données.
- Tests existants couvrent files en attente/en erreur, inbox, quarantaines, valeurs mal typées, profils inactifs et files vides.

**À FAIRE :** tests instrumentés de concurrence avec une capture qui arrive pendant l'ouverture du sélecteur SAF et pendant l'import ; arrêt brutal du processus aux mêmes fenêtres.

## Lot 515 — restauration cloud et progression Coach

**AUDITÉ — COMPORTEMENT CONSERVATEUR**

- Le payload cloud accepte une progression Coach absente pour les anciens enregistrements.
- Si elle est présente, elle doit correspondre à l'identifiant du profil restauré et passer le validateur.
- Si elle est absente, le callback de restauration reçoit `null` : la progression locale existante ne doit pas être remplacée par une progression vide.
- La restauration cloud de profil ne transporte pas les images ; elle ne peut réutiliser que des URI d'images déjà locales et associées à la même analyse.

**À FAIRE :** test instrumenté de restauration ancienne avec progression locale préexistante, redémarrage, et contrôle que la progression et les images locales restent accessibles.

## Lot 516 — OCR Robot et transfert

**BLOQUÉ POUR L'EXTRACTION COMPLÈTE**

- Le détecteur reconnaît la catégorie Robot et certains noms/valeurs explicitement libellés, mais ne reconstitue pas de façon fiable les statistiques, bonus et compétences de plusieurs robots.
- Aucun corpus anonymisé de captures annotées n'est disponible dans ce lot.
- Aucun parseur spéculatif n'est ajouté : une mauvaise association de statistiques pourrait corrompre les fiches Robot.
- L'export ZIP transporte les images déjà référencées par les analyses ; il ne garantit pas les captures en attente dans l'inbox ou la file OCR. Le lot 514 bloque donc l'export tant que ces éléments ne sont pas traités.

**À FAIRE :** fournir un corpus anonymisé et annoté couvrant plusieurs mises en page, langues, niveaux et états de qualité.

## Lot 517 — départ/exclusion Alliance

**À FAIRE — DÉCISION MÉTIER ET TRANSACTION SERVEUR MANQUANTES**

- Les contrôles de rang sont pilotés par le serveur ; le transfert R5 existant ne constitue pas une API de départ/exclusion.
- Les règles de départ du dernier R5, de transfert de direction, de demandes/invitations en attente et de concurrence doivent être définies avant d'écrire une RPC.
- Aucun changement de membership, migration distante ou suppression de données n'a été effectué.
- Un départ Alliance ne doit jamais supprimer profil joueur, progression Coach, captures, sauvegardes ou jeton FCM.

## Bilan et limites de validation

- **CORRIGÉ :** prédicat exact de vérification du chemin et du SHA-256 de l'archive, avec quatre tests ciblés écrits.
- **AUDITÉ :** garde-fous d'export/import face aux captures en attente et comportement conservateur des anciennes sauvegardes cloud.
- **BLOQUÉ :** OCR Robot complet faute de corpus annoté.
- **À DÉCIDER :** règles transactionnelles de départ/exclusion Alliance.
- **NON EXÉCUTÉ :** aucun test, lint, build, GitHub Actions ou APK lancé.
- Aucune donnée joueur, archive cloud, capture, secret ou configuration/migration Supabase distante modifiée.
- `main` reste intact ; K et N restent réservés à la validation finale et à l'APK.
