# Lots 453 à 457 — stabilité Android, détection et captures

Branche auditée : `android/rebuild-from-main`
Base auditée : `5d2085308526b3d867b500d9632ad43926a39928`
Périmètre : lecture statique ciblée de `GameForegroundMonitorService`, `UsageStatsDetector`, `ScreenCaptureConsentActivity`, `MainActivity`, `LandsOfJailApp`, des nettoyeurs de captures et du manifeste Android.

## Lot 453 — Détection du jeu et Usage Access

**AUDITÉ — protections existantes**
- La permission Usage Access est vérifiée avant le démarrage du service, puis à chaque cycle de surveillance.
- Une révocation détectée arrête le service, annule le polling, réinitialise l'état des événements et retire les notifications/barres flottantes.
- Une `SecurityException` entre le contrôle AppOps et `queryEvents` est traitée comme une permission indisponible.
- Le curseur UsageStats est protégé par verrou ; la fenêtre de requête est bornée, chevauche les lectures et se réinitialise lors d'un recul de l'horloge.

**À VALIDER SUR APPAREIL**
- Révocation/réactivation de Usage Access pendant que le jeu est ouvert.
- Passage veille/réveil et changement d'heure système pendant la surveillance.
- Comportement réel sur API Android supportées, notamment versions récentes.

## Lot 454 — MediaProjection et cycle de vie du service

**AUDITÉ — protections existantes**
- Le manifeste déclare les permissions et types de service au premier plan nécessaires à la surveillance et à la projection.
- La capture n'est déclenchée qu'après le consentement système explicite.
- Une seule capture/projection est acceptée à la fois ; le service refuse une seconde demande pendant une capture active.
- La résolution et la largeur du buffer sont bornées avant allocation ; le bitmap intermédiaire est recyclé même si la copie/coupe échoue.
- Le callback MediaProjection, le délai de 3,5 secondes et les chemins d'erreur libèrent projection, VirtualDisplay et ImageReader.
- Les échecs de capture avant commit suppriment la source temporaire ; après commit, elle est conservée pour reprise.

**À VALIDER SUR APPAREIL**
- Arrêt forcé du processus à chaque étape entre consentement, allocation ImageReader, capture JPEG et commit de l'inbox.
- Révocation via l'indicateur de confidentialité Android pendant la capture.
- Échec de démarrage du service au premier plan et mémoire insuffisante sur appareils réels.

## Lot 455 — Identité du profil pendant une capture

**AUDITÉ — protections existantes**
- L'identifiant du profil est transmis depuis l'activité de consentement au service et utilisé pour la clé d'inbox dédiée au profil.
- La capture en attente n'est intégrée à l'écran actif que si son `profileId` correspond au profil actuellement sélectionné ; sinon l'inbox reste en attente.
- Les lectures/quarantaines de l'inbox et les écritures concurrentes passent par `BackupStorageCoordinator.withExclusive`.

**RISQUE À CORRIGER / TESTER**
- Le service remplace actuellement un identifiant de profil absent ou blanc par `profile-main`. Même si le service est non exporté et que le chemin normal transmet l'identifiant, ce fallback masque une requête interne mal formée et pourrait rattacher une capture au mauvais profil.
- Recommandation : refuser la capture si l'extra de profil est absent/blanc, plutôt que choisir silencieusement le profil principal. Ajouter un test de non-publication et de non-écriture dans l'inbox dans ce cas.
- Ajouter un test de changement de profil pendant le dialogue de consentement puis pendant le staging ; vérifier que la capture reste attachée au profil d'origine et n'est jamais fusionnée dans le profil actif.

## Lot 456 — Durabilité de la file de captures

**AUDITÉ — protections existantes**
- Le JPEG MediaProjection est créé dans le stockage privé ; la file d'inbox est commitée avant publication à l'interface.
- Le staging copie les URI sources vers `analysis-captures`, puis persiste la file d'analyse ; l'inbox source n'est effacée qu'après vérification de la présence de l'élément dans la file durable.
- Le nettoyage de la source MediaProjection est effectué après le commit de retrait de l'inbox, sous le verrou de stockage.
- Les imports/exports vérifient l'état de capture non résolu avant de poursuivre.

**À VALIDER**
- Injecter des échecs de commit SharedPreferences aux étapes inbox, file d'analyse et retrait de l'inbox.
- Vérifier reprise après arrêt du processus entre copie de l'image et commit de la file, puis entre commit de la file et retrait de l'inbox.
- Vérifier qu'une URI persistée mais illisible ou une permission de partage révoquée n'entraîne ni perte silencieuse ni boucle infinie.

## Lot 457 — Nettoyage et récupération des fichiers orphelins

**AUDITÉ — protections existantes**
- Les nettoyeurs ne ciblent que des noms générés, des fichiers réguliers dans les répertoires privés canoniques et des fichiers âgés d'au moins 24 heures.
- Un état de file corrompu ou une référence incohérente suspend le nettoyage au lieu de supprimer à l'aveugle.
- Les captures récentes et les images référencées par les profils/files sont préservées.

**RISQUE RÉSIDUEL / TESTS**
- Les nettoyeurs sont lancés dans un `LaunchedEffect` et leurs parcours de scan/suppression ne sont pas eux-mêmes enveloppés dans `BackupStorageCoordinator.withExclusive`. Le seuil de 24 heures réduit fortement le risque pour les nouveaux fichiers, mais la coordination n'est pas formellement atomique avec tous les producteurs/consommateurs.
- Avant toute modification, ajouter des tests de concurrence déterministes : création/staging pendant le scan, référence ajoutée pendant le nettoyage, suppression d'un fichier déjà consommé et état de file corrompu.
- Une évolution devra prendre le verrou commun autour du snapshot des références et de la suppression, après vérification de l'ordre des verrous pour éviter tout interblocage.

## Bilan et statut

- **FAIT :** audit statique des cinq domaines et documentation des protections observées.
- **ÉCRIT NON EXÉCUTÉ :** aucun nouveau test dans ce lot.
- **À FAIRE :** refuser l'identité de profil manquante ; tests de processus tué, de permission révoquée, de changement de profil et de concurrence des nettoyeurs.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON MODIFIÉ :** aucun fichier applicatif, aucune donnée locale/cloud, aucun secret, aucune migration Supabase.
- `main` reste intact ; les lots K et N restent réservés à la validation et à la génération finale de l'APK.

Ce rapport est un audit de code, pas une validation sur appareil. Les scénarios indiqués « à valider » ne sont pas déclarés réussis.
