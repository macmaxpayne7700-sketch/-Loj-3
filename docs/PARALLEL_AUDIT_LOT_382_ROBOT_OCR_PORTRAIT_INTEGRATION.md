# Lot 382 — Intégration réelle de l'identification des robots

## Vérifications effectuées

Relecture statique du parseur OCR, du flux d'enregistrement des captures, de l'écran Robots, du modèle RobotRecord, du matcher de portraits et de ses tests.

## Constats confirmés

1. `LandsOfJailOcrParser.parseLocalOcrText` reconnaît uniquement les identités présentes dans son catalogue local restreint.
2. Le niveau d'un robot n'est associé que si le libellé et la valeur sont sur la même ligne OCR que le nom.
3. La puissance, la rareté, les bonus/modules et les compétences ne sont pas extraits pour les robots. Les nombres des lignes voisines ne sont volontairement pas rattachés au robot.
4. Le résultat `LocalOcrExtraction.robots` est bien transmis à `ScreenshotAnalysis.robots`, puis fusionné dans les robots du profil.
5. `RobotPortraitMatcher` sait refuser les portraits faibles, ambigus ou de dimensions incompatibles et consolide les variantes d'un même identifiant. Toutefois, aucune référence à `RobotPortraitMatcher` n'existe dans le flux `LandsOfJailApp` inspecté : le matcher n'est donc pas intégré à l'analyse réelle des captures.
6. L'écran Robots permet la saisie manuelle des champs manquants et conserve les alertes d'incertitude tant que l'utilisateur ne confirme pas explicitement les données.

## Décision de sécurité

Ne pas ajouter de parser de statistiques fondé sur la proximité de lignes : sans boîtes OCR, coordonnées et captures de référence annotées, il risquerait d'attribuer les statistiques d'un robot à un autre ou de confondre les valeurs de l'interface.

Ne pas prétendre que le matcher protège déjà l'application tant qu'il n'est pas branché à un flux de portrait vérifié.

## Travaux restant nécessaires

- Obtenir des captures de fiches robots représentatives, avec portrait, nom, niveau, puissance, rareté, bonus/modules et compétences visibles.
- Préserver les coordonnées/boîtes des éléments OCR pour associer les libellés et valeurs dans une même fiche.
- Définir les règles de confiance par champ et les libellés multilingues réellement présents.
- Fournir un catalogue local de portraits vérifiés, puis intégrer le matcher au flux d'analyse avec seuil et marge conservateurs.
- Ajouter des tests de non-mélange entre deux robots présents sur une même capture et des tests de persistance/merge.
- Valider sur appareil les variantes de résolution, langues et cadrages.

## Statut

- Nom du robot : extraction locale partielle, tests écrits mais non exécutés.
- Niveau : uniquement si explicite sur la même ligne.
- Puissance / rareté / bonus / compétences : non extraits.
- Matcher portrait : utilitaire isolé, non intégré au flux réel.
- Association portrait-statistiques : non validée.
- Aucun test, lint, build, workflow Actions, APK ou changement Supabase exécuté dans ce lot.
