# Lots 235 à 239 — OCR robots : contrat, corpus et sécurité

Branche : `android/rebuild-from-main`
HEAD de départ : `0e3a37b8dc25aed056d4c3ac26f1b14f4f40044b`
Fichiers contrôlés : `LandsOfJailOcrParser.kt`, `ScreenRecognitionEngine.kt`, `GameModels.kt`, `RobotsScreen.kt`, tests OCR.
Aucun développement OCR robot ni aucune exécution de test dans ce lot.

## Lot 235 — séparation catégorie détectée / statistiques extraites
**ÉTAT : CATÉGORIE PRÉSENTE, EXTRACTION ROBOT ABSENTE.**

- `ScreenRecognitionEngine` classe les captures dans la catégorie `robots` à partir d'indices lexicaux et de noms de robots.
- `LocalOcrExtraction` expose texte brut, catégorie, puissance, ressources, héros et éléments incertains.
- Il n'expose aucun champ `robots` ou `RobotRecord`.
- `LandsOfJailOcrParser.parseLocalOcrText()` construit des ressources et des héros ; aucun parseur robot ne produit de statistiques structurées.

**Conclusion :** reconnaître une capture de robot ne signifie pas lire les statistiques. Aucun robot ne doit être créé automatiquement à partir de la seule catégorie.

## Lot 236 — modèle de données disponible
**ÉTAT : MODÈLE ET ÉDITEUR MANUEL PRÉSENTS.**

`GameModels.kt` contient déjà :
- `RobotRecord` et `RobotSkill` ;
- identité canonique des noms ;
- fusion prudente des observations ;
- `applyManualRobotEdit()` qui conserve l'incertitude sauf confirmation explicite.

`RobotsScreen.kt` permet ajout/édition manuels, nom, niveau, puissance, rareté et compétences. Le modèle permet donc de recevoir de futures extractions, mais le branchement OCR n'existe pas encore.

**À FAIRE :** définir le contrat d'extraction qui remplit ce modèle sans confondre champs absents, champs illisibles et valeurs zéro.

## Lot 237 — champs OCR et niveaux de confiance
**ÉTAT : SPÉCIFICATION À ÉTABLIR.**

Champs à traiter séparément :
- nom/identité robot ;
- niveau ;
- puissance ;
- rareté ;
- bonus et statistiques secondaires ;
- compétences, nom et niveau ;
- langue détectée ;
- source de chaque champ (OCR, catalogue ou confirmation manuelle).

Chaque champ doit conserver texte brut, valeur normalisée, confiance et raison d'incertitude. Une valeur non lue ne doit jamais être convertie en zéro ou en valeur par défaut. Les compétences doivent rester incertaines si nom ou niveau est incomplet.

## Lot 238 — corpus de référence et anonymisation
**ÉTAT : BLOQUÉ POUR UNE EXTRACTION FIABLE.**

Aucun corpus annoté de captures robot anonymisées n'est présent dans les fichiers consultés. Sans captures réelles couvrant langues, raretés, niveaux, écrans et variantes, il serait dangereux d'inventer des règles regex ou des coordonnées de champs.

**ÉLÉMENT REQUIS :** captures robot anonymisées, une par écran/variante, avec annotation manuelle des champs attendus et des valeurs exactes. Retirer pseudo, ID joueur, alliance, serveur, notifications et toute donnée privée. Les captures doivent rester séparées par langue et type d'écran.

## Lot 239 — tests, seuils et intégration
**ÉTAT : TESTS À CRÉER APRÈS CORPUS.**

Plan :
- tests unitaires par champ et langue ;
- chiffres ambigus (0/O, 1/I, séparateurs milliers/décimales) ;
- rareté/compétence manquante ou partiellement visible ;
- plusieurs robots sur une capture ;
- capture tronquée, basse résolution, contraste et rotation ;
- déduplication et fusion sans écraser une donnée déjà confirmée ;
- score de confiance par champ et seuil de revue manuelle ;
- test de non-régression prouvant qu'une extraction incertaine ne remplace jamais un robot vérifié.

Le moteur OCR chinois/japonais/coréen et le parcours russe Tesseract existent, mais le sélecteur d'application reste limité à FR/EN/DE/TR/RU/ZH. Le choix de langue robot devra réutiliser les moteurs existants, sans annoncer un support validé avant corpus.

## Prochaine vague
- 240–244 : Coach Cage chef/participant et Tumulte par rôle, entrées disponibles et limites des recommandations.
- 245–249 : catalogue progression, provenance des coûts et couverture bâtiment/recherche.
- 250–254 : restauration ressources, icônes et dashboard ; matrice de parité.

Aucune capture utilisateur utilisée ou modifiée, aucune donnée joueur touchée, aucun test/build/Actions/APK. `main` intacte. Lots K et N réservés à la fin.
