# Lots 653–667 — audit sécurité Supabase, archives cloud et stabilité Android

Branche : `android/rebuild-from-main`
Base : `8d54c076388c3a707b0b97e0f25d71aa87ebd82b`

Audit statique du code Android, des tests présents et des migrations locales. Aucune connexion au projet Supabase distant, aucune requête SQL exécutée, aucun test/build/lint/Actions lancé.

## Groupe F — Authentification et Supabase (lots 653–657)

### Lot 653 — cycle de session
**GARDE-FOUS PRÉSENTS.** Authentification, rafraîchissement et déconnexion partagent `sessionRefreshMutex`. Les jetons sont chiffrés avec AES/GCM via Android Keystore et les préférences sont écrites avec `commit()`. Le rafraîchissement vérifie que la session stockée n'a pas changé avant d'écrire les nouveaux jetons. La déconnexion tente de révoquer la session distante, puis efface localement les jetons même si le réseau est indisponible.

### Lot 654 — identité pendant les opérations
**CODE ET TESTS PRÉSENTS.** Les opérations multi-profils épinglent l'identifiant du compte de départ. Les tests vérifient le rejet d'un changement de compte. Le téléchargement d'archive contrôle à nouveau l'identité après le flux HTTP; l'envoi TUS finalise son checkpoint sous verrou de session et vérifie l'identité attendue. Il reste à compléter la matrice de tests de concurrence avec des interruptions réseau et des changements de compte réels.

### Lot 655 — RLS/RPC et migrations
**AUDIT LOCAL PARTIEL.** La migration de stockage des archives crée un bucket privé et des politiques SELECT/INSERT/DELETE limitées au dossier UUID du propriétaire. La migration de la liste développeurs active RLS et retire les privilèges directs des rôles client. La fonction de retrait d'une demande Alliance verrouille la ligne, vérifie le propriétaire et l'état pending avant suppression. Les migrations locales ont été lues, mais ni l'historique distant ni les policies réellement déployées n'ont été interrogés. Aucun changement distant effectué.

### Lot 656 — secrets, FCM et signature
**PARTIEL.** Le code Android documente l'usage d'une clé publishable et n'intègre pas de service_role dans le dépôt audité. La suppression de session tente aussi de désenregistrer le token FCM. La présence et la validité des secrets GitHub, du keystore de publication et de la configuration Firebase ne peuvent pas être prouvées par la seule lecture du code. À valider dans la phase finale sans afficher ni recopier les secrets.

### Lot 657 — erreurs réseau/session
**PARTIEL.** Les erreurs d'authentification, d'expiration et d'identité sont gérées à plusieurs points. Une matrice complète de tests pour 401/403/429/5xx, timeout, mode hors ligne, jeton expiré et révocation reste à exécuter.

## Groupe G — archives et restauration cloud (lots 658–662)

### Lot 658 — contenu ZIP
**CODE ET TESTS PRÉSENTS.** L'archive locale est conçue pour exporter les profils joueurs, les données de progression et les images associées, sans exporter les jetons d'authentification ni les préférences sans rapport. Le test d'archive couvre plusieurs structures et valeurs invalides. La parité exacte de chaque clé historique doit rester suivie dans le test de migration.

### Lot 659 — limites, chemins et intégrité
**GARDE-FOUS PRÉSENTS.** Limites de taille physique, manifeste, entrée, nombre d'images/profils, validation des nombres, chemins et SHA-256 sont présents dans le module d'archive. Le flux de téléchargement vérifie taille annoncée, taille reçue, chemin propriétaire et empreinte avant de remettre le fichier au restaurateur.

### Lot 660 — reprise TUS
**CODE PRÉSENT, TEST DE FAUTE À COMPLÉTER.** Checkpoint de reprise chiffré, validation de l'hôte de l'URL TUS, désactivation des redirections et finalisation conditionnée par l'identité de session sont présents. Les cas de panne à chaque frontière réseau doivent encore être simulés.

### Lot 661 — téléchargement/import
**CODE ET TESTS PARTIELS.** Destination temporaire neuve dans le cache privé, contrôle du propriétaire et vérification SHA-256 existent. La validation complète téléphone → cloud → tablette doit être réalisée sur deux appareils, sans désinstaller l'application tablette et sans effacer le téléphone source.

### Lot 662 — parité ZIP / cloud
**À FINALISER.** L'archive ZIP locale et le transport cloud utilisent le même format d'archive, mais le contrôle de parité de toutes les données métier et des captures doit être exécuté sur un jeu de profils représentatif.

## Groupe H — stabilité Android (lots 663–667)

### Lot 663 — permissions
**CODE PRÉSENT.** Usage Access et overlay sont déclarés et vérifiés par l'interface. L'overlay reste optionnel.

### Lot 664 — services, notifications et MediaProjection
**CODE PRÉSENT.** Les permissions de service au premier plan, MediaProjection et notifications sont déclarées. La capture passe par une activité de consentement non exportée; le manifeste documente l'absence d'AccessibilityService et d'injection d'entrées.

### Lot 665 — démarrage et arrière-plan
**À VALIDER SUR APPAREIL.** L'existence des services et des contrôles de permission ne prouve pas la stabilité sur démarrage à froid, veille, arrêt système, économie d'énergie et redémarrage du jeu.

### Lot 666 — mémoire, OCR et annulation
**PARTIEL.** Des bornes de tailles existent pour les archives et les flux de capture. La matrice de pression mémoire, annulation de coroutine et gros lots OCR reste à exécuter sur appareils réels.

### Lot 667 — manifeste, stockage et sauvegardes
**GARDE-FOUS PRÉSENTS.** `allowBackup=false`; permissions limitées aux besoins déclarés; la capture exige une action explicite et le consentement MediaProjection. Il faut encore contrôler le comportement sur les versions Android réellement ciblées.

## Points restant ouverts
1. Tests d'intégration d'authentification et changements de compte pendant les opérations réseau.
2. Audit distant des RLS/RPC uniquement après autorisation et dans un mode strictement en lecture.
3. Vérification des secrets/keystore sans divulgation.
4. Test complet d'archive et restauration sur téléphone et tablette.
5. Tests de stabilité Android sur appareils réels.

## Garanties de cette session
- Aucun secret n'a été lu ni affiché.
- Aucun changement de schéma, données ou configuration Supabase distante.
- Aucun profil, archive, capture ou compte supprimé.
- Aucun test/build/lint/workflow Actions/APK exécuté.
- `main` intacte.
