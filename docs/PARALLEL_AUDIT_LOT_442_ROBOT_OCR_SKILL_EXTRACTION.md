# Lot 442 — état réel de l'extraction OCR des fiches robots

Branche : `android/rebuild-from-main`.
Code : `android/app/src/main/java/com/landsofjail/assistant/ocr/LandsOfJailOcrParser.kt`.
Blob observé : `796dd908200f06286f532376406b7f1e162a2331`.
Tests : `android/app/src/test/java/com/landsofjail/assistant/ocr/LocalRobotOcrRegressionTest.kt`.
Blob test : `a9e2305fbaf0215cc50ca0567c45777ab0246b6c`.

## État confirmé par lecture

Le parseur local actuel crée bien des `RobotRecord` pour les identités reconnues dans `KNOWN_ROBOTS`. Il sait extraire certains champs uniquement lorsqu'ils sont explicitement libellés sur la même ligne :
- niveau ;
- puissance ;
- rareté.

Les valeurs restent incertaines et demandent une vérification manuelle. Si plusieurs identités robot figurent sur une même ligne, le parseur conserve les identités mais n'attribue aucune statistique, faute de géométrie fiable. Les lignes suivantes ne sont pas utilisées pour compléter une fiche.

Le parseur ne construit pas de `RobotSkill` et n'extrait pas les compétences. Le test `doesNotInventRobotStatsOrSkillsFromNearbyNumbers` vérifie explicitement qu'un nombre voisin étiqueté « Skill » ne devient pas une compétence.

## Couverture de tests écrite, non exécutée
Le fichier couvre notamment :
- identité connue et alias canonique ;
- niveau explicitement présent sur la ligne de l'identité ;
- refus d'attribuer les statistiques depuis une ligne suivante ;
- refus de faux robots à partir d'un bâtiment ou d'un nom inconnu ;
- refus d'inventer puissance, rareté ou compétences à partir de nombres proches ;
- refus de partager les statistiques entre deux robots sur une même ligne ;
- libellés de niveau/puissance/rareté chinois, japonais, coréens et russes ;
- confirmation manuelle explicite et conservation de l'incertitude.

## Décision
- Identité et statistiques élémentaires : code présent, avec garde-fous de provenance.
- Compétences/modules/bonus OCR : absents du parseur local actuel.
- Portraits : matcher séparé présent ; la validation sur corpus réel reste ouverte.
- Ne pas ajouter de regex globale sur les nombres de compétences. Il faut un corpus de captures annotées, une association par zone/carte, un niveau de confiance par champ et une confirmation utilisateur avant de considérer les résultats comme fiables.
- Garder ouverts les tests multilingues et instrumentés, puis la validation sur appareil.

Aucun code ni donnée joueur modifié. Aucun test, build, workflow Actions ou APK lancé.
