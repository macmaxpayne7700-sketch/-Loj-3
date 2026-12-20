# Lots 628–647 — audit croisé OCR, Alliance, Coach et captures

Date de l'audit : 2026-12-15
Branche : `android/rebuild-from-main`
Base vérifiée avant rapport : `f6fb1e47bac82c50c4d6c8be32b2f7893e0fcb8f`

Ce document consigne des constats de code et de tests existants. Il ne transforme pas un audit en fonctionnalité terminée. Aucun test, build, lint ou workflow GitHub Actions n'a été exécuté.

## Groupe A — OCR robots (lots 628–632)

### Lot 628 — chaîne capture → OCR → enregistrement
**CODE PRÉSENT / AUDITÉ.** `LandsOfJailOcrParser.parseLocalOcrText` produit des `RobotRecord` depuis des noms connus et des champs explicitement libellés. La reconnaissance ML Kit est multilingue (latin, chinois, japonais, coréen) et le russe dispose d'un passage Tesseract optionnel. Le branchement complet depuis les captures jusqu'à la persistance doit encore être validé en test d'intégration.

### Lot 629 — séparation des cartes
**GARDE-FOU PRÉSENT.** Si plusieurs identités robot sont détectées sur une même ligne, le parseur n'attribue aucune statistique à ces identités. Il n'existe pas dans les fichiers audités de preuve d'une segmentation géométrique des cartes avant parsing. Ne pas lever cette protection sans détection de régions vérifiable.

### Lot 630 — champs et provenance
**PARTIEL.** Niveau, puissance et rareté peuvent être lus seulement lorsqu'ils sont explicitement libellés sur la ligne de l'identité. Les compétences ne sont pas extraites par ce parseur. Les enregistrements OCR restent incertains et demandent confirmation manuelle. Les tests de régression couvrent les libellés multilingues, les lignes suivantes et les valeurs non attribuées.

### Lot 631 — portraits
**CODE PRÉSENT / INTÉGRATION À CONFIRMER.** `RobotPortraitMatcher` compare des pixels à des modèles locaux vérifiés, regroupe les variantes par identifiant et refuse les scores faibles, les marges insuffisantes et les identités incohérentes. Le code ne fabrique pas de catalogue. La recherche d'appelants de `RobotPortraitMatcher.match` n'a pas permis d'établir son intégration au flux réel : à confirmer par une recherche plus ciblée et un test de bout en bout.

### Lot 632 — corpus annoté
**À FAIRE.** Aucun jeu d'images annotées et validées n'a été établi pendant cet audit. Aucun exemple synthétique ne sera présenté comme capture réelle.

## Groupe B — Alliance (lots 633–637)

### Lots 633–634 — demandes et identité
**CODE ET TESTS PRÉSENTS, COUVERTURE PARTIELLE.** Le code de récupération relit les adhésions et demandes du compte authentifié. Les tests vérifient la récupération d'une adhésion, le suivi des demandes et le rejet d'un résultat si le compte ou l'alliance change.

### Lots 635–636 — départ, exclusion, suppression et succession R5
**À VALIDER.** Le test existant documente le transfert R5 vers un membre R4, mais cela ne suffit pas à démontrer l'atomicité des scénarios de départ, exclusion ou suppression. Il faut encore auditer les opérations serveur et leurs échecs partiels.

### Lot 637 — notifications et reprise
**PARTIEL.** Des tests dédiés aux notifications et à la visibilité push existent dans l'arborescence. Leur comportement sur changement de compte, refus de permission et reprise après arrêt doit être validé séparément.

## Groupe C — Coach et ressources (lots 638–642)

### Lots 638–639 — inventaire et coûts
**CODE ET TESTS PRÉSENTS.** Le modèle distingue les coûts vérifiés en jeu, les références communautaires et les données à confirmer. Le calcul n'intègre pas les stocks non confirmés dans les quantités manquantes.

### Lots 640–641 — prérequis et objectifs
**CODE ET TESTS PRÉSENTS, CATALOGUE À COMPLÉTER.** Les tests couvrent l'ordre des prérequis, les dépendances manquantes, les cycles et les étapes bloquées. Les durées inconnues ne sont pas inventées. Cela valide le moteur de calcul, pas l'exhaustivité des données de progression du jeu ni toutes les routines SvS.

### Lot 642 — couverture des domaines
**À AUDITER.** La présence des domaines dans le modèle ne prouve pas que chaque niveau, coût et objectif soit documenté avec une source fiable.

## Groupe D — captures (lots 643–647)

### Lot 643 — autorisation MediaProjection
**CODE PRÉSENT.** L'activité de consentement existe. Le comportement doit rester lié à une autorisation explicite du système.

### Lot 644 — attribution au profil
**GARDE-FOUS PRÉSENTS, TEST DE BOUT EN BOUT À FAIRE.** Des protections d'identité de profil ont été ajoutées dans les lots antérieurs. Il reste à démontrer qu'une capture ne peut pas être réattribuée à un autre profil lors d'un changement de session.

### Lot 645 — boîte de réception durable
**CODE ET TESTS PRÉSENTS.** Le parseur de boîte de réception conserve les URI valides et signale les valeurs mal formées. Le journal de quarantaine conserve plusieurs valeurs corrompues, migre le format historique et refuse de supprimer la valeur d'origine si le journal est trop volumineux ou saturé. Un test de concurrence existe.

### Lot 646 — nettoyage
**CODE ET TESTS PRÉSENTS, SCÉNARIOS SYSTÈME À VALIDER.** Des tests couvrent le nettoyage des sources après copie durable et les échecs de nettoyage. La validation sur appareil Android reste nécessaire.

### Lot 647 — matrice de régression
**PARTIELLE.** Des tests unitaires/Robolectric existent pour le parseur et la quarantaine. Il manque encore une validation intégrée sur appareil couvrant consentement, arrêt du processus, reprise, changement de profil et persistance effective.

## Décisions de sécurité conservées

- Ne pas attribuer une statistique à plusieurs robots sans preuve de segmentation.
- Ne pas inventer compétences, portraits de référence ou données de progression.
- Ne pas supprimer la source d'une capture avant copie durable.
- Ne pas considérer les tests présents comme exécutés dans cette session.
- Aucun changement de données ou schéma Supabase distant.
- Aucun build, test, lint, workflow Actions ou APK lancé.
- `main` n'a pas été modifiée.

## État après audit

Lots 628–647 : **audit documenté, fonctionnalités présentes identifiées et lacunes consignées**. Ce lot de documentation ne vaut pas clôture fonctionnelle. Les prochains travaux doivent cibler les lacunes d'intégration OCR robot, l'atomicité Alliance et les tests appareil de capture.
