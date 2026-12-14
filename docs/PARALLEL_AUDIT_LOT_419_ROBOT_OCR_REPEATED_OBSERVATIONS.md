# Lot 419 — Robot OCR: lignes répétées (réévalué au Lot 420)

## Constat initial

Le parseur ne conservait que la première ligne contenant une identité de robot connue. Le Lot 419 a temporairement tenté de fusionner les lignes répétées portant le même nom pour compléter puissance et rareté.

## Décision de sécurité

Cette fusion automatique a été annulée au Lot 420 : sans coordonnées/boîtes OCR, deux occurrences du même nom peuvent être deux fiches distinctes dans une capture composite. Fusionner leurs statistiques pourrait mélanger les robots.

Le parseur conserve donc une seule occurrence par identité reconnue dans cette extraction et ne rattache aucune statistique provenant d'une ligne sans identité. Les robots restent marqués comme nécessitant une vérification.

## État

La tentative de fusion du Lot 419 est remplacée par la protection conservatrice du Lot 420. Les tests de non-régression couvrent les lignes voisines et les identités répétées. Les tests sont écrits mais non exécutés. Aucun build, workflow Actions ou APK n'a été lancé.
