# Audit parallèle 6113–6152 — catalogues de progression et entraînement

## Périmètre inspecté
- `ForticladCostCatalog.kt` et `ForticladCostCatalogTest.kt`
- `TroopTrainingCatalog.kt` et `TroopTrainingCatalogTest.kt`
- `ProgressionCatalog.kt` et `ProgressionCatalogTest.kt`
- `ProgressionCoachScreen.kt` : chargement du profil de progression, synchronisation des stocks observés et actions de gestion des objectifs.

## Résultats

### Catalogue Forticlad
- Sept identifiants de bâtiments distincts, dix étapes par bâtiment.
- Les tests présents vérifient le nombre de bâtiments, l'unicité des identifiants, les coûts FC/AFC positifs ou nuls et plusieurs valeurs de référence des étapes 9 et 10.
- Les commentaires indiquent explicitement que les montants sont des références communautaires et doivent être confirmés en jeu.
- Aucun défaut de calcul ou de structure démontré dans le périmètre inspecté.

### Entraînement des troupes
- Trois types de troupes et onze paliers par type.
- Les tests vérifient la continuité des paliers, les quatre ressources, les liens sources, les conditions Saison 4/recherche du palier XI, les calculs par quantité, zéro et saturation en cas de dépassement de Long.
- Les coûts unitaires sont non négatifs et la durée est non négative à la construction des lignes.
- La multiplication saturée évite le débordement signé ; les quantités négatives sont rejetées.
- Aucun défaut logique démontré. La date de vérification des lignes est une donnée éditoriale statique (26/11/2026) : cet audit de code ne constitue pas une revalidation des chiffres publiés par le wiki ni des changements du jeu.

### Catalogue de progression
- Les tests vérifient plusieurs catalogues bâtiment, continuité des niveaux documentés, provenance communautaire, date de consultation, coûts/durées publiés et arrêt explicite des tableaux lorsque les valeurs supérieures ne sont pas suffisamment établies.
- Les notes de prérequis restent distinctes des dépendances effectivement calculées ; les valeurs communautaires ne sont pas étiquetées « vérifiées en jeu ».
- Aucun défaut démontré dans les règles et données couvertes par les tests consultés.

### Écran Coach de progression
- Le profil est chargé dans un effet lié au contexte et à l'identifiant de profil ; les actions de sauvegarde sont désactivées tant que le chargement n'a pas abouti.
- Les erreurs de chargement conservent les données précédentes et affichent un message localisé.
- Les stocks OCR invalides ne sont pas convertis en quantités ; les observations incertaines sont transmises comme non confirmées et fusionnées via la politique dédiée.
- Les changements d'objectif passent par une sauvegarde synchronisée sous le verrou `BackupStorageCoordinator`.
- Aucun défaut de concurrence ou d'isolation suffisamment démontré dans les chemins examinés.

## Décision
Aucun correctif de code n'est justifié par les éléments examinés. Rapport seul, afin de ne pas modifier des données de jeu communautaires sans preuve indépendante.

## Limites
- Les tests cités ont été lus mais non exécutés, conformément à la consigne de différer la campagne globale.
- Pas de vérification en jeu des coûts, temps, noms ou conditions d'accès.
- Pas de lint, compilation, build, APK ni GitHub Actions lancés.
- Aucune opération Supabase, aucune écriture de production.
- Dépôt de travail : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`. Le dépôt GitHub 1 n'a pas été modifié.
