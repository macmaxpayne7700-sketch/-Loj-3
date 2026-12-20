# Audit parallèle — lots 4193–4212

## Périmètre
Audit de l'extraction OCR locale et de la transmission des observations au Coach IA, avec contrôle du parseur multilingue et de ses tests de régression.

## Défaut confirmé
Le moteur ML Kit sélectionne bien le reconnaisseur chinois pour la langue ZH, et les passes OCR conservent les caractères Unicode. En revanche, les expressions de reconnaissance des six ressources du parseur local ne contenaient pas d'alias chinois. Les libellés chinois reconnus par ML Kit restaient donc dans le texte brut mais n'étaient pas convertis en ResourceRecord; ils ne pouvaient pas alimenter le Coach IA.

## Correction
Dans `LandsOfJailOcrParser.kt`, ajout des alias chinois simplifiés et traditionnels aux six catégories existantes :
- nourriture : 粮食, 食物 ;
- bois : 木材 ;
- acier : 钢材, 鋼材 ;
- essence : 汽油 ;
- diamants : 钻石, 鑽石 ;
- or : 黄金, 黃金.

Les identifiants canoniques, l'ordre de priorité des ressources, l'analyse numérique et la provenance OCR existants sont conservés. Aucun stock n'est confirmé automatiquement par ce changement.

## Tests ajoutés
Dans `MultilingualResourceOcrRegressionTest.kt` :
- `recognizesSimplifiedAndTraditionalChineseResourceLabels`
- `recognizesTraditionalChineseResourceLabels`

Les tests vérifient les six ressources et les valeurs numériques; le premier vérifie aussi qu'aucune puissance n'est inventée.

## Vérifications et limites
- Sources et tests existants consultés avant modification.
- Fichiers modifiés publiés sur `android/rebuild-from-main`.
- Tests écrits mais volontairement non exécutés conformément à la consigne de différer la campagne globale.
- Aucun lint, build, compilation, APK ou workflow GitHub Actions lancé.
- Les audits de migration/propriété des profils et d'isolation cloud précédents restent inchangés; ce groupe ne modifie aucun stockage ni donnée utilisateur.

## Commits
- Parseur : `c325e2cb8e7d26a8e6e01fc847cbddcc3647647a`
- Tests : `b03125d2ceae62df9e1a3b516944000ba9bcac28`
