# Groupe 3333–3352 — audit ciblé des écarts OCR robots et langues

Date : 16/12/2026
Branche : `android/rebuild-from-main`
Nature : audit documentaire/statique ciblé ; aucun code applicatif modifié.

## Périmètre contrôlé
Réexamen des écarts encore ouverts dans le registre maître (issue #5) et dans `docs/PARALLEL_AUDIT_LOTS_100_104.md`, en particulier :
- P3.4–P3.6 : reconnaissance des robots et langues OCR ;
- P5.3–P5.4 : activation et couverture des neuf langues applicatives ;
- lots 100–101 : limites connues du parseur OCR robot et du modèle `AppLanguage`.

## Résultats confirmés par les audits déjà enregistrés
1. Le parseur OCR local décrit dans le rapport ne produit pas de `RobotRecord` ni de `RobotSkill`. Le modèle robot et la correction manuelle existent, mais ils ne prouvent pas une extraction OCR locale fiable.
2. Le matching de portrait ne peut pas déduire le niveau, la rareté ou les compétences. Étendre cette reconnaissance à partir de nombres ou de mots isolés serait risqué.
3. Le rapport documente six langues applicatives actives (FR, EN, DE, TR, RU, ZH). Les moteurs OCR ZH/JA/KO et le passage RU ne signifient pas que JA/KO/IT sont disponibles dans l'interface et tous les parcours applicatifs.
4. L'activation de IT/JA/KO exige une migration coordonnée des préférences, ressources, libellés, écrans, erreurs, notifications, Coach et contenus dynamiques ; ajouter seulement des valeurs d'enum créerait une couverture incomplète.

## Décision
- OCR robots : conserver le comportement prudent actuel ; ne pas activer d'extraction automatique avant constitution d'un corpus réel annoté (écrans liste/détail/compétences, langues et variantes), définition des champs et mesure des faux positifs.
- Langues : ne pas exposer de langue partiellement traduite. La prochaine étape doit être un inventaire exhaustif des ressources et des branches `when`, puis une stratégie de migration et de tests de couverture pour FR/EN/DE/TR/RU/ZH/IT/JA/KO.
- Aucun changement de code n'est justifié par les seuls éléments documentaires relus dans ce groupe. Les écarts restent ouverts et ne sont pas déclarés résolus.

## Validation et protection
- Audit documentaire réalisé ; pas de test exécuté.
- Aucun build, compilation, lint, APK ou workflow Actions lancé.
- Aucune donnée utilisateur, capture, archive, profil, compte, session, jeton ou donnée Supabase modifiée ou supprimée.
- `main` et les branches historiques restent intactes.
