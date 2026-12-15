# Lots 793–812 — écran unique de sauvegarde et restauration

Branche : `android/rebuild-from-main`
HEAD de départ : `9c6e9f102731ac518cbde454d832e6dda9c2cac2`
Décision utilisateur du 15/12/2026 : Supabase uniquement comme fournisseur Cloud au lancement ; Google Drive et pCloud sont différés.

## Lots 793–800 — audit de l'organisation existante

- **793 — Localiser les opérations ZIP** : export/import local étaient lancés depuis le menu de sauvegarde de la barre supérieure de `LandsOfJailApp.kt`.
- **794 — Localiser le Cloud profil** : `CloudPlayerProfileBackupCard.kt` gère les profils joueurs Supabase.
- **795 — Localiser le ZIP Cloud complet** : la même carte gère aussi l'envoi, l'historique et la restauration des archives ZIP cloud.
- **796 — Localiser la restauration locale** : les callbacks de restauration ZIP et les contrôles de concurrence restent dans `LandsOfJailApp.kt`.
- **797 — Vérifier les protections ZIP** : les flux existants contrôlent les captures en attente, l'autosauvegarde, les opérations concurrentes et la confirmation de restauration.
- **798 — Vérifier l'adoption** : la préparation de l'adoption du profil actif passe elle aussi par un export ZIP vérifié.
- **799 — Identifier la fragmentation** : les opérations Cloud étaient dans Paramètres, les opérations ZIP locales dans le menu supérieur.
- **800 — Décision UI** : regrouper les actions dans Paramètres, sans créer un second mécanisme de sauvegarde ni toucher au format d'archive.

## Lots 801–808 — changements de code

- **801 — Nouveau bloc « Sauvegarde et restauration »** dans `SettingsScreen.kt`, avec explication Cloud Supabase + ZIP local.
- **802 — Action « Exporter ZIP »** déplacée dans ce bloc et reliée au lanceur SAF existant.
- **803 — Action « Importer ZIP »** déplacée dans ce bloc ; elle ouvre toujours la confirmation existante avant restauration.
- **804 — Adoption du profil actif** déplacée dans le même bloc et reliée au même export ZIP vérifié.
- **805 — Paramètres de l'écran** : callbacks explicites ajoutés pour exporter, importer et préparer l'adoption.
- **806 — Câblage principal** : callbacks reliés aux fonctions et états déjà détenus par `LandsOfJailApp.kt`; aucune logique de stockage parallèle ajoutée.
- **807 — Menu supérieur** : suppression de l'ancien menu ZIP afin d'éviter deux emplacements pour les mêmes opérations.
- **808 — Langues** : nouveaux libellés de ce bloc disponibles dans les six langues applicatives actuellement actives (FR/EN/DE/TR/RU/ZH).

## Lots 809–812 — périmètre et contrôles

- **809 — Cloud** : Supabase reste le seul fournisseur Cloud initial ; aucun connecteur Google Drive ou pCloud ajouté.
- **810 — Authentification** : la carte de compte Supabase reste distincte ; l'écran de sauvegarde n'expose aucun jeton ni secret.
- **811 — Contrôle statique** : callbacks et points d'appel retrouvés dans les deux fichiers mis à jour ; l'ancien menu ZIP et son état Compose ne sont plus référencés dans le fichier principal.
- **812 — Validation** : compilation, tests, Lint, rendu Android et essais sur téléphone/tablette non exécutés conformément à la consigne de ne pas lancer de validation globale/APK avant la fin des chantiers.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/ui/SettingsScreen.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`

## Statut honnête

- **Code modifié** : oui, les actions ZIP locales et l'adoption sont désormais proposées dans Paramètres, à côté des opérations Cloud.
- **Audit statique** : effectué sur les callbacks et les zones de composition concernées.
- **Tests écrits/exécutés** : aucun nouveau test ; aucun test exécuté.
- **Build/Lint/APK/appareil** : non exécutés.
- **Supabase distant** : aucune modification de schéma, politique, stockage ou donnée.
- **main** : inchangée.

La validation finale devra vérifier l'affichage sur petit écran, l'ouverture des sélecteurs SAF, la confirmation avant import, la reprise après annulation et la cohabitation des actions ZIP locales avec le ZIP Cloud.
