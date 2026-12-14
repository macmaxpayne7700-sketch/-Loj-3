# Lots 75–79 — reprise parallèle (14/12/2026)

Branche : `android/rebuild-from-main`. Aucun build, test, workflow Actions ou APK lancé.

## Lot 75 — FCM : minimisation de la lecture de l'annonce
- **FAIT / CODE MODIFIÉ** : `send-alliance-push/index.ts` ne sélectionne plus que `id, alliance_id, author_user_id` dans `alliance_messages`.
- **VÉRIFIÉ statiquement après écriture** : aucun accès à `source.title`, `source.body` ou `source.category`; le push reste limité aux métadonnées non confidentielles.
- Commit : `a93171f005dd5ad49aae6b4861b6344c994a9d2d`.
- **À FAIRE** : tests Edge, déploiement, configuration Firebase et test d'appartenance révoquée. Aucun déploiement ni secret consulté.

## Lot 76 — ZIP : pic mémoire export/import
- **AUDITÉ — NON MODIFIÉ** : export garde les images décodées en `ByteArray` dans `imageBytes`, puis construit une map `entries` contenant le payload complet avant ZIP.
- **AUDITÉ — NON MODIFIÉ** : import conserve les entrées décompressées dans `Map<String, ByteArray>`; les images peuvent donc occuper une part importante de la mémoire.
- **GARANTIES À PRÉSERVER** : plafond 160 Mio, 32 Mio/image, 16 Mio/profils, 1 Mio/manifeste, central directory, comparaison des entrées locales/centrales, SHA-256, validation avant commit, rollback et annulation.
- **À FAIRE P0** : staging image par fichier et copie/hash en flux à l'export et à l'import ; ne conserver en mémoire que JSON de métadonnées. Pas de refactor risqué sans tests de panne.

## Lot 77 — OCR robot local
- **ÉCART CONFIRMÉ** : `LocalOcrExtraction` ne contient que puissance, ressources, héros et éléments incertains.
- **ÉCART CONFIRMÉ** : `parseLocalOcrText` n'émet aucun `RobotRecord` / `RobotSkill`. La reconnaissance de catégorie robot ne constitue pas l'extraction de fiche.
- **À FAIRE** : extracteur robot dédié avec champs niveau/puissance/rareté/bonus/compétences/langues, revue de confirmation, protection des valeurs manuelles et corpus annoté. Ne jamais inventer un champ absent de l'OCR.

## Lot 78 — Alliance : départ et expulsion
- **ABSENT CONFIRMÉ** : aucune méthode repository `leaveAlliance` ou `removeAllianceMember`; aucun contrôle UI correspondant repéré dans `AllianceScreenRestored.kt`.
- **À FAIRE** : RPC transactionnelles, verrouillage alliance, dernier R5 protégé, autorisation R4/R5, nettoyage cohérent des demandes/invitations/notifications et confirmation UI. Interdiction de DELETE direct depuis Android.

## Lot 79 — langues UI
- **ÉCART TOUJOURS OUVERT** : six langues actives seulement (FR, EN, DE, TR, RU, ZH). IT/JA/KO restent absentes du sélecteur et de la couverture UI complète ; ES hors périmètre.
- **À FAIRE** : inventaire exhaustif des chaînes et ressources avant ajout cohérent des neuf langues, puis tests de couverture et fallback.

## Bilan
- **FAIT** : minimisation de la requête FCM (Lot 75).
- **AUDITÉ NON MODIFIÉ** : Lots 76–79.
- **BLOQUÉ / À FAIRE** : streaming ZIP, extraction robot locale, départ/expulsion Alliance, couverture neuf langues ; tests, déploiement FCM et essais appareils restent réservés aux lots de validation.
- Aucun profil, image, compte, sauvegarde, secret, token FCM ou donnée joueur supprimé/modifié.
