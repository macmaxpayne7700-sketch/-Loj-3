# Lots 90–94 — langues, OCR robots et Coach

Branche : `android/rebuild-from-main`.
Périmètre : audit statique ciblé du modèle de langue, notifications FCM, parseur OCR local et recommandations Cage. Aucun build, test, workflow Actions, APK ou déploiement lancé.

## Lot 90 — langue des notifications FCM
- **FAIT / CODE EXISTANT** : le serveur `send-alliance-push` ne sélectionne que `id, alliance_id, author_user_id` pour l'annonce ; le payload FCM contient seulement `recipient_user_id`, `message_id` et `screen`, jamais le titre ou le corps.
- **FAIT / CODE EXISTANT** : Android ignore le contenu texte éventuel du payload et construit un message générique depuis la langue du profil actif.
- **ÉCART CONFIRMÉ** : `resolveFcmFallbackLabels` ne gère que FR/TR/RU/ZH/DE/EN. IT/JA/KO retombent sur le français. Les tests affirment explicitement « six langues » et le repli français pour une langue IT.
- **À FAIRE** : ajouter les libellés IT/JA/KO avec tests dédiés, une fois la politique de langue applicative unifiée.

## Lot 91 — langues applicatives réellement activées
- **ÉCART CONFIRMÉ** : `AppLanguage` ne déclare que FR/TR/RU/ZH/DE/EN. Le modèle et les libellés exhaustifs du Coach sont donc à six langues ; IT/JA/KO ne sont pas des choix applicatifs actifs dans ce modèle.
- **PRÉCAUTION** : ajouter trois valeurs d'enum seules ne suffirait pas. Les `when` exhaustifs, libellés, écrans, ressources, notifications, prompts serveur, formatage et préférences doivent être traités ensemble.
- **À FAIRE** : audit de couverture complet des neuf langues visées (FR/EN/DE/TR/RU/ZH/IT/JA/KO). ES reste exclu selon la décision du projet.

## Lot 92 — OCR local des robots
- **ÉCART CONFIRMÉ** : `LocalOcrExtraction` expose puissance, ressources, héros et éléments incertains, mais aucun champ robots.
- **ÉCART CONFIRMÉ** : `parseLocalOcrText` crée des `HeroRecord` et `ResourceRecord`, sans produire de `RobotRecord` ni de `RobotSkill`. Le fallback local ne peut donc pas restituer la fiche robot structurée lorsque l'analyse serveur échoue.
- **FAIT / CODE EXISTANT** : la reconnaissance ML Kit spécialisée ZH/JA/KO et le passage Tesseract RU existent ; ils ne constituent pas en eux-mêmes un parseur robot.
- **À FAIRE** : concevoir un extracteur robot dédié avec niveau, puissance, rareté, bonus et compétences, avec score/état incertain explicite, sans écraser les champs manuels confirmés. Nécessite corpus d'images étiquetées avant d'activer l'extraction automatique.

## Lot 93 — Coach Trial Cage
- **FAIT / GARDE-FOU EXISTANT** : le texte du Coach distingue leader et participant, décrit les choix de héros/compétences et présente les ratios 0/10/90, 1/9/90 avec Ada sous condition, et 0/0/100 comme candidats à vérifier en rapports de combat.
- **FAIT / PRÉCAUTION EXISTANTE** : le texte demande de vérifier le Rally Bonus en jeu et ne présente pas ces ratios comme des vérités universelles.
- **À FAIRE** : relier toute exception Ada à une compétence de guerre exacte, confirmée et de niveau requis, et non à une simple correspondance de mots-clés. Auditer le chemin serveur et les preuves de roster avant modification.

## Lot 94 — couverture de tests des écarts
- **FAIT / CODE EXISTANT** : tests FCM pour six langues, profil actif, fallback français, erreurs fatales ; ils documentent aussi l'absence actuelle d'IT/JA/KO.
- **À FAIRE** : tests de bout en bout du payload sans texte, changement de compte, retrait d'alliance entre envoi et réception ; tests de parsing robot avec faux positifs, OCR multilingue et préservation des valeurs manuelles ; tests de tous les libellés neuf langues.
- **BLOQUÉ JUSQU'AU CORPUS** : aucune extraction robot locale automatique ne doit être déclarée fiable sans échantillons annotés et taux d'erreur mesuré.

## Bilan
- **AUDITÉ NON MODIFIÉ** : lots 90–94.
- **FAIT / CONFIRMÉ PAR LECTURE** : payload FCM sans texte ; fallback notification générique ; six langues réellement déclarées ; parseur OCR local sans sortie RobotRecord/RobotSkill ; conseils Cage explicitement présentés comme candidats à vérifier.
- **À FAIRE** : harmonisation neuf langues, extracteur robot local prudent, audit compétence Ada exacte, couverture de tests.
- Aucun profil, archive, capture, compte, secret ou token modifié/supprimé.
