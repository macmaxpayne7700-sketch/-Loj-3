# Lot 426 — libellés multilingues explicites pour l'OCR robot

## Correction intégrée

Le parseur local robot reconnaît désormais, en plus des libellés existants, des libellés explicites de niveau, puissance et rareté en chinois, japonais, coréen et russe.

- Niveau : variantes françaises/anglaises, allemandes et russes, plus 等级 / 等級 / レベル / 레벨.
- Puissance : 战斗力 / 戰鬥力 / 战力 / 戰力 / 戦闘力 / 戦力 / 전투력, ainsi que мощь.
- Rareté : 稀有度 / レアリティ / 희귀도 / редкость, avec les valeurs textuelles correspondantes.
- Les statistiques ne sont toujours rattachées que lorsqu'elles sont explicitement libellées sur la même ligne que l'identité reconnue du robot.
- Les robots extraits restent marqués « à vérifier » ; aucune compétence, aucun bonus ni aucune identité inconnue ne sont inventés.

## Tests ajoutés

Dans `LocalRobotOcrRegressionTest.kt` :
- exemples chinois, japonais et coréen pour niveau / puissance / rareté ;
- exemple russe équivalent ;
- vérification que le robot reste incertain après extraction.

## Limites

- Les noms de robots restent limités au catalogue local connu ; ce lot ne traduit ni n'ajoute de nouvelles identités.
- Les compétences, modules, bonus et portraits ne sont pas reconstruits.
- Aucun corpus de captures réelles n'a encore été validé.
- Les tests sont écrits mais non exécutés.

## Références de commits

- Parseur : `86ed0e6635958678107e8eb38587f1a300604ced`
- Tests : `419b68cb61badd2437ceb99a22df92d3ec3bd227`

**Statut : code et tests intégrés, validation d'exécution restante.** Aucun build, lint, workflow Actions ou APK n'a été lancé.
