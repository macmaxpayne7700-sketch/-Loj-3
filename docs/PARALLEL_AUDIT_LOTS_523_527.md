# Lots 523 à 527 — progression, stockage, Alliance et OCR

Branche : `android/rebuild-from-main`
Base : `be7ea6ce96e0b0ed8e4ba963009ffef2dda6e29b`

## Lot 523 — dépendances de progression

**TESTS AJOUTÉS — NON EXÉCUTÉS**

Dans `ProgressionCoachTest.kt`, deux cas supplémentaires couvrent :
- une étape qui dépend d'elle-même : elle doit être classée cyclique, pas simplement bloquée ;
- une étape dont le prérequis manque et une étape dépendante en aval : les deux restent bloquées, sans être classées cycliques.

Le calculateur existant distingue déjà les cycles, les dépendances manquantes et les étapes bloquées en aval. Aucun coût ou stock de joueur modifié.

## Lot 524 — coordination des sauvegardes locales

**AUDITÉ — TESTS DE CONCURRENCE EXISTANTS**

`BackupStorageCoordinator` utilise un `ReentrantLock` partagé pour les opérations exclusives, l'allocation des générations d'autosave et l'invalidation avant restauration. Les tests existants vérifient la sérialisation des opérations, l'attente de génération pendant l'import et l'invalidation des écritures en attente.

**À FAIRE :** tests instrumentés d'arrêt brutal pendant export/import et de panne réelle de commit SharedPreferences sur appareils. Les tests JVM ne prouvent pas la durabilité après coupure d'alimentation.

## Lot 525 — permissions Alliance

**TESTS AJOUTÉS — NON EXÉCUTÉS**

Dans `AllianceUiPermissionsTest.kt`, deux tests ajoutés :
- normalisation des rangs serveur (espaces et casse) ;
- un statut développeur ne donne pas de droits de gestion sans rang serveur R4/R5 reconnu.

La fonction est une projection des permissions UI. Elle ne remplace jamais les contrôles RLS/RPC côté serveur. Les opérations de départ/exclusion et succession du dernier R5 restent à spécifier avant toute modification distante.

## Lot 526 — OCR Robot

**AUDITÉ — EXTRACTION VOLONTAIREMENT CONSERVATRICE**

Les tests existants confirment :
- seuls les robots connus et les valeurs explicitement libellées sur la même ligne sont associés ;
- les statistiques proches mais situées sur une autre ligne ne sont pas attribuées automatiquement ;
- plusieurs identités sur une ligne rendent les champs incertains ;
- les alias sont normalisés sans fusionner des valeurs ambiguës ;
- les compétences ne sont pas inventées à partir de nombres voisins.

**BLOQUÉ :** extraction fiable des bonus/compétences multi-cartes, faute de corpus anonymisé annoté. Pas de parseur spéculatif ajouté.

## Lot 527 — garde de transfert des captures

**AUDITÉ — BLOCAGE PRÉVENTIF CONFIRMÉ**

`hasUnresolvedCaptureBackupState` examine les files d'analyse, inbox de captures MediaProjection, inbox de partage, profils inactifs et marqueurs de quarantaine. Toute capture en attente, en erreur ou valeur corrompue bloque l'export ZIP. Les éléments terminés ou explicitement ignorés ne le bloquent pas.

**À FAIRE :** essais appareil avec captures reçues pendant l'ouverture du sélecteur SAF, arrêt du processus et redémarrage après quarantaine.

## Bilan

- **FAIT :** quatre nouveaux tests unitaires écrits : deux progression et deux permissions Alliance.
- **AUDITÉ :** coordination de stockage, prudence OCR Robot et garde de transfert des captures.
- **NON EXÉCUTÉ :** aucun test, lint, build, GitHub Actions ou APK.
- Aucune donnée joueur, capture, archive cloud, secret ou migration Supabase distante modifiée.
- `main` reste intact ; K/N réservés à la validation finale et à l'APK.
