# Lot 443 — provenance robot par champ : audit de conception

Date : 2026-12-25
Branche : `android/rebuild-from-main`

## Résultat de la revue

Fichiers relus sur la branche :
- `model/GameModels.kt` (RobotRecord, preserveRobotReviewUncertainty, mergeRobotRecords, applyManualRobotEdit)
- `ui/RobotsScreen.kt`
- `ocr/RobotPortraitMatcher.kt`
- `RobotRecordMergeTest.kt`
- lots historiques 431 et audit du pipeline OCR.

## Constat précis

`RobotRecord` expose actuellement un seul indicateur `incertain` et une seule raison pour les champs niveau, puissance et rareté. Dans `mergeRobotRecords`, `chooseValue` reçoit ce même indicateur global pour chacun de ces trois champs. Par conséquent, une incertitude sur la rareté ou la puissance peut faire traiter le niveau comme incertain ; inversement, le niveau principal n'a pas de provenance indépendante.

Les compétences disposent déjà de `RobotSkill.incertain` et d'une raison propre : leur provenance est plus fine que celle des champs du robot.

`preserveRobotReviewUncertainty` conserve le drapeau global et les drapeaux de compétences, mais ne peut pas reconstruire une provenance par champ qui n'existe pas dans le modèle.

L'éditeur `RobotsScreen` ne propose qu'une confirmation globale « J'ai vérifié toutes les données ». Il ne permet pas de confirmer le niveau sans confirmer puissance, rareté et toutes les compétences.

## Décision de sécurité

Aucun changement de modèle ni migration n'est appliqué dans ce lot : ajouter des booléens par champ sans auditer chaque producteur OCR, chaque chemin de fusion, l'éditeur et les anciens JSON risquerait de promouvoir silencieusement des données incertaines.

## Conception requise avant correction

1. Introduire une provenance explicite et rétrocompatible pour niveau, puissance et rareté (états confirmée / OCR incertain / absente-inconnue, ou modèle équivalent).
2. Définir une règle de migration des anciens profils : ne jamais transformer automatiquement un ancien champ globalement incertain en champ confirmé ; conserver le statut conservateur.
3. Mettre à jour tous les producteurs (OCR serveur, OCR local, revue de capture, création/édition manuelle), les sérialisations ZIP/cloud et les copies de profils.
4. Remplacer la confirmation globale par une validation par champ, en conservant une action « tout confirmer » explicite si utile.
5. Adapter la fusion pour arbitrer chaque champ et chaque compétence indépendamment ; une capture incertaine ne doit jamais écraser une valeur confirmée.
6. Ajouter des tests de compatibilité anciens JSON, fusion champ par champ, changement de profil, ZIP/cloud round-trip et données manquantes.

## Statut

- Défaut structurel de provenance : **CONFIRMÉ PAR REVUE STATIQUE**.
- Correctif applicatif : **NON APPLIQUÉ** (attend cartographie exhaustive des producteurs).
- Tests : existants pour incertitude globale/compétences ; **tests champ-par-champ à écrire après définition du modèle**.
- Build / Actions / APK : **NON LANCÉS POUR CE LOT**.
- Aucune donnée joueur, archive, compte, secret ou donnée Supabase modifiée.
