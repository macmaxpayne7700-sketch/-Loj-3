# Lots 250 à 254 — ressources, icônes, SvS et objectifs

Branche : `android/rebuild-from-main`
HEAD de départ : `d4f0bc7e33280e94442c9c3741264de25f0b1eb7`
Fichiers contrôlés : `ResourcesScreen.kt`, `GameModels.kt`, `PlayerProfileBackupArchive.kt`, tests associés.
Audit statique ; aucun test/build/Actions/APK exécuté.

## Lot 250 — icônes des ressources
**ÉTAT : ICÔNES PRÉSENTES, MAPPING GÉNÉRIQUE.**

L'inventaire affiche des emojis selon le nom reconnu : nourriture, bois, acier, carburant/essence, diamant/gemme et or ; les ressources non reconnues reçoivent une icône générique de colis.

**À FAIRE :** comparer avec les icônes officielles du jeu et les noms OCR français/anglais/allemand/turc/russe/chinois. Le mapping par sous-chaîne peut confondre des noms ou ignorer une ressource spéciale ; créer un identifiant canonique stable et un mapping par ressource. Ne pas remplacer une icône inconnue par une icône trompeuse.

## Lot 251 — préparation SvS
**ÉTAT : CHECKLIST PRÉSENTE ET STOCKÉE DANS LE PROFIL.**

`SavedPlayerProfile` contient `svsPreparationChecks` (cinq cases). `ResourcesScreen` affiche le compte des préparatifs terminés et permet de réinitialiser la checklist. Les libellés sont fournis en FR/EN/DE/TR/RU/ZH.

**À FAIRE :** valider la sauvegarde multi-profils et ZIP, puis vérifier les formulations en jeu. Les tâches doivent rester des rappels configurables, pas des actions automatiques.

## Lot 252 — objectifs personnels
**ÉTAT : TROIS OBJECTIFS PRÉSENTS ET STOCKÉS DANS LE PROFIL.**

`SavedPlayerProfile` contient `objectivePower`, `objectiveTroops`, `objectiveResources`. L'écran propose puissance, troupes et ressources, et le texte indique que les objectifs sont conservés sur l'appareil.

**À FAIRE :** vérifier qu'ils suivent le profil actif lors des changements de profil, qu'ils restent dans le ZIP et qu'ils sont restaurés sans fusion avec les objectifs d'un autre profil. Définir les formats numériques et unités pour permettre au Coach de comparer les valeurs sans interprétation ambiguë.

## Lot 253 — cohérence ressources / OCR / Coach
**ÉTAT : INCERTITUDES PRÉSERVÉES ; MAPPING ET COMPLÉTUDE À VALIDER.**

Les ressources incertaines sont affichées avec une raison ; le moteur de progression ne les utilise pas comme stock confirmé. Les quantités sont normalisées par identifiant canonique à la frontière du calcul.

**À FAIRE :** tester alias et noms localisés, séparateurs de milliers, valeurs abrégées, ressource manquante, doublons et capture partielle. L'icône ne doit jamais servir à déduire une quantité ou une identité incertaine.

## Lot 254 — sauvegarde des données ressources
**ÉTAT : MODÈLE PROFIL ET ARCHIVE INCLUENT LES DONNÉES ; VALIDATION APPAREIL MANQUANTE.**

Le modèle de profil sauvegarde inventaire, puissance, progression Forticlad, préparation SvS et objectifs. Le ZIP sérialise les profils et les préférences locales validées. Les contrôles d'import refusent les niveaux/stades invalides.

**À FAIRE :** comparer profil source et profil restauré champ par champ sur deux appareils, y compris les ressources incertaines et les valeurs manquantes. Aucun test appareil n'a encore été réalisé.

## Prochaine vague
- 255–259 : recommandations de dépenses, stocks confirmés et objectifs automatiques.
- 260–264 : audit de la validation Android et plan de tests de panne.
- 265–269 : navigation globale, déconnexion et changements de profil/compte.

Aucune donnée joueur modifiée, aucun test/build/Actions/APK. `main` intacte. Lots K et N réservés à la fin.
