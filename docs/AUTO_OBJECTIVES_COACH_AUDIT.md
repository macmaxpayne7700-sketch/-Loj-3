# Objectifs automatiques du Coach — audit et critères

Date : 20 décembre 2026  
Branche : `android/rebuild-from-main`

## État vérifié dans le code

- `ProgressionCoachScreen` est accessible depuis `Ressources → Coach`.
- À l'ouverture du Coach, le profil local est chargé par `ProgressionProfileMigration.load`.
- Les stocks de ressources reconnus sont fusionnés avec les stocks du profil. Les observations vides ou incertaines ne remplacent pas une quantité confirmée.
- `suggestNextBuildingObjectives(profile)` propose le niveau de bâtiment suivant uniquement si la ligne de catalogue est complète et ses coûts suffisamment fiables.
- `addConfirmedBuildingObjectivesAutomatically(profile, now)` crée jusqu'à trois objectifs de bâtiment uniquement à partir de niveaux confirmés. La création est idempotente et conserve les objectifs déjà présents.
- Les observations OCR incertaines restent des propositions « à vérifier » et ne deviennent pas des objectifs actifs sans confirmation.
- Le tableau de bord affiche déjà une carte « Priorités du Coach » avec jusqu'à trois suggestions et un raccourci vers `Ressources → Coach`.

## Limite restante importante

La génération et la sauvegarde des objectifs confirmés sont déclenchées par le `LaunchedEffect` de `ProgressionCoachScreen`. Elles ne sont donc pas encore centralisées dans le pipeline commun de capture/profil. Une capture validée ne garantit pas à elle seule la création immédiate d'un objectif si le Coach n'est pas ouvert. Le tableau de bord affiche les suggestions calculées à partir du profil, mais cela ne remplace pas ce déclenchement central.

Les objectifs personnels saisis dans `Ressources → Objectifs` restent distincts des objectifs automatiques de bâtiments.

## Comportement cible

Le Coach doit générer des objectifs à partir des données réellement connues du profil actif, et non de valeurs génériques :

- puissance du joueur, seulement si l'OCR ou la saisie est suffisamment fiable ;
- ressources disponibles et besoins calculés ;
- bâtiments et niveaux enregistrés ;
- héros possédés, niveaux, étoiles et compétences ;
- robots identifiés et niveau de confiance ;
- progression des événements et tâches réellement suivies ;
- capacité de marche et effectifs connus, si ces données sont disponibles.

Chaque objectif doit inclure priorité, raison, données utilisées, progression actuelle, cible, échéance éventuelle, date de calcul et confiance. Les objectifs incertains doivent rester en attente de confirmation plutôt que d'afficher une fausse progression.

## Cycle de mise à jour à terminer

1. Déclencher le recalcul après une capture validée et une modification du profil, même si l'écran Coach n'est pas ouvert.
2. Centraliser la règle de génération et de sauvegarde afin d'éviter deux implémentations divergentes.
3. Ne pas écraser une correction manuelle sans conserver son origine et son historique.
4. Dédupliquer les objectifs équivalents, même si les libellés diffèrent selon la langue.
5. Si les données sont insuffisantes, expliquer ce qui manque et proposer une capture ou une saisie ciblée.
6. Afficher pourquoi un objectif est prioritaire et ce qui débloque la prochaine étape.

## Interface

- Conserver les raccourcis rapides existants et l'accès direct au tableau de bord.
- Afficher les objectifs prioritaires dans le tableau de bord sans créer un nouvel onglet obligatoire.
- Conserver une page de détail accessible depuis le raccourci Objectifs.
- Distinguer visuellement « automatique », « confirmé », « à vérifier » et « manuel ».
- Localiser toutes les chaînes dans FR, EN, DE, TR, RU, ZH et IT.

## Garde-fous

- Ne jamais inventer une puissance, un niveau, un inventaire ou une échéance.
- Ne pas produire de cible de ressources sans formule documentée et données suffisantes.
- Les objectifs liés aux événements doivent utiliser la période et les règles actuellement confirmées.
- Le joueur garde le contrôle : possibilité de mettre en pause, ignorer ou corriger un objectif.
- Les objectifs automatiques ne doivent pas déclencher d'achat, de dépense ou d'action dans le jeu.

## Tests d'acceptation

- Profil vide : aucun objectif chiffré fictif ; explication des données manquantes.
- Profil partiel : objectifs limités aux données confirmées.
- Mise à jour OCR : progression recalculée sans doublons de ressources.
- Capture validée sans ouvrir l'écran Coach : objectif recalculé et sauvegardé.
- Changement de profil actif : objectifs isolés par profil, sans fuite entre comptes.
- Hors ligne : dernière génération connue clairement datée, pas de fausse synchronisation.
- Sept langues actives : libellés, états, raisons et erreurs traduits.
- Vérification sur appareil avant APK final.

## Statut

Les suggestions de bâtiments, la création automatique des objectifs confirmés à l'ouverture du Coach, la protection des observations incertaines et la carte de priorités du tableau de bord sont présentes dans le code. La centralisation du déclenchement après capture/profil, la priorisation transversale à partir des données fiables (puissance, héros, robots, événements, troupes), les tests d'intégration et la validation sur appareil restent à faire. Les tests existants ne sont pas considérés comme exécutés tant qu'un rapport CI ne le confirme pas.


## Audit complémentaire — liaison OCR bâtiments (20 décembre 2026)

Lecture statique de `LandsOfJailOcrParser.kt`, `GameModels.kt` et du parcours de validation dans `LandsOfJailApp.kt` :

- `ScreenshotAnalysis` transporte puissance, ressources, héros, robots et champs incertains, mais aucun enregistrement structuré de bâtiments/niveaux.
- Le parseur local repère actuellement le niveau du Bureau du directeur / QG dans `PowerMetric.niveauPrisonOuQG`. Cette donnée isolée n'est pas convertie en `ProgressionLevelRecord` ni en observation `progression:level:warden_office`.
- `mergeNewAnalysis()` fusionne les données de capture dans l'état du compte, puis la validation sauvegarde le `SavedPlayerProfile`. Aucun pont vers le stockage `ProgressionProfileMigration` n'est présent dans ce parcours.
- Le profil de progression sait déjà enregistrer des observations de niveaux avec provenance et conserver la distinction confirmé/incertain ; c'est le raccord entre capture, validation explicite et stockage par profil qui manque.

**Conclusion de sécurité :** ne pas créer un objectif automatique à partir de `niveauPrisonOuQG` tant que le parseur n'associe pas sans ambiguïté cette valeur au bon compte, au bon écran et à un niveau confirmé. Il faut d'abord étendre le modèle de capture avec des observations de bâtiments traçables, puis les fusionner dans le profil Coach du même identifiant de compte, sous le verrou de stockage existant. Les niveaux incertains doivent rester en revue.

Ce point précise la limite du cycle de mise à jour ci-dessus : le déclenchement central ne suffit pas à lui seul ; la capture ne transporte pas encore les niveaux de bâtiments comme données structurées. Aucun code applicatif modifié, aucun test exécuté, aucun workflow ni APK lancé pendant cet audit.

## Audit complémentaire — persistance et verrouillage du Coach (20 décembre 2026)

Lecture de `ProgressionProfileMigration.kt` et `ProgressionCoachScreen.kt` :

- Le profil Coach est stocké séparément du `SavedPlayerProfile`, sous la clé SharedPreferences `progression_profile_<profileId>`. Il possède aussi un marqueur de migration par profil.
- `ProgressionProfileMigration.load(context, profileId)` valide l'identifiant de profil, effectue la migration historique si nécessaire, puis lit/initialise le profil sous `BackupStorageCoordinator.withExclusive`.
- L'enregistrement actuel est assuré par `saveProgressionProfile`, fonction privée de l'écran Coach. Elle valide l'identifiant et les horodatages, puis écrit le JSON et le marqueur de migration sous le même verrou. Cette fonction privée ne peut donc pas être appelée directement par le pipeline de capture.
- L'effet de synchronisation des ressources et de création des objectifs automatiques est lui aussi situé dans `ProgressionCoachScreen`. Il se déclenche quand l'écran Coach est composé et que son profil est chargé.
- Le pipeline `mergeNewAnalysis()` est synchrone et met à jour l'état Compose du compte actif. Il ne peut pas appeler directement une API suspendue de migration/lecture du Coach sans orchestration coroutine et contrôle de l'identité du profil au moment de la sauvegarde.

**Étape technique nécessaire avant centralisation :** déplacer la validation et l'écriture du profil Coach dans une API de couche data (suspendue ou explicitement verrouillée), puis faire partager cette API par l'écran Coach et le pipeline de capture. Le travail doit capturer le `profileId` au moment de la capture, vérifier qu'il est toujours celui attendu avant commit, fusionner avec le profil Coach le plus récent sous le verrou et ne jamais remplacer un niveau confirmé par une lecture incertaine. Ne pas imbriquer deux appels à `BackupStorageCoordinator.withExclusive`.

Aucun changement applicatif dans cet audit : la centralisation nécessite d'abord une API de persistance partagée et le modèle structuré de niveaux de bâtiments décrit dans la section précédente. Aucun test exécuté, aucun workflow ni APK lancé.


## Mise à jour — pont de capture vers le profil Coach (20 décembre 2026)

Les audits précédents ci-dessus décrivent l'état avant le commit `3e7f1b5`. Le raccord de persistance des niveaux de bâtiments est maintenant présent :

- Après confirmation explicite de la capture dans la fenêtre de vérification, `LandsOfJailApp` transmet les observations structurées au profil Coach identifié par le même `profileId` que le profil de jeu enregistré.
- Le changement de profil est bloqué pendant la revue de capture ; l'identifiant utilisé pour les deux écritures est donc celui capturé au début de la confirmation.
- `ProgressionProfileStore.update` relit le profil Coach le plus récent, applique la transformation sous `BackupStorageCoordinator.withExclusive`, valide la propriété et les horodatages, puis commit le profil.
- `recordBuildingLevelCapture` stocke les lectures OCR sous `progression:level:<buildingId>`, avec provenance `AUTOMATIC_UNCERTAIN` lorsque la lecture n'est pas confirmée. La confiance OCR est conservée et les confirmations manuelles gardent leur priorité.
- Un test unitaire couvre la conservation d'un niveau manuel confirmé et l'enregistrement distinct d'une nouvelle lecture OCR incertaine.

**Limite qui reste :** ce pont persiste les niveaux après validation de la capture, mais ne déclenche pas encore à lui seul la génération centrale des objectifs. Les objectifs confirmés sont toujours générés à l'ouverture de l'écran Coach. Les niveaux OCR incertains restent des propositions à vérifier, pas des objectifs actifs.

Tests ajoutés mais non exécutés. Aucun workflow ni APK lancé.


## Mise à jour — recalcul central après capture (20 décembre 2026)

Le point d'entrée de persistance partagé `ProgressionProfileStore.updateAfterApprovedCapture` est ajouté. Il relit le profil Coach actif sous verrou, enregistre les niveaux OCR de la capture, puis exécute la génération idempotente des objectifs confirmés dans la même mise à jour durable. Le parcours de validation des captures utilise désormais cette entrée ; le recalcul ne dépend donc plus de l'ouverture de l'écran Coach.

Les niveaux OCR non confirmés restent incertains et ne créent pas d'objectif actif à eux seuls. En revanche, les niveaux déjà confirmés présents dans le profil peuvent produire leurs objectifs dès qu'une capture validée déclenche le recalcul.

Test ajouté pour vérifier ce déclenchement tout en conservant la provenance incertaine de la nouvelle lecture. Test non exécuté. La synchronisation des ressources reste actuellement déclenchée à l'ouverture du Coach.


## Mise à jour — synchronisation des ressources après capture (20 décembre 2026)

Le parcours de capture validée transmet maintenant aussi les lignes de ressources à `ProgressionProfileStore.updateAfterApprovedCapture` (commits `025eb30` et `5de1b26`).

- Les quantités numériques finies, entières et non négatives sont normalisées par identifiant de ressource canonique.
- Les stocks sont fusionnés avec l'historique du Coach ; une ligne OCR incertaine ne remplace pas un stock confirmé existant.
- Les doublons ayant des quantités contradictoires pour une même ressource dans la capture sont conservés comme indication non confirmée et ne sont pas inscrits comme observation fiable dans l'historique du calculateur.
- Les entrées manuelles conservent leur priorité sur les captures automatiques.
- Les valeurs non numériques ou non entières sont ignorées pour le calcul, sans conversion approximative.
- Un test unitaire couvre la priorité manuelle, les lignes incertaines et les doublons contradictoires.

**Périmètre restant :** puissance, héros et robots restent gérés par le profil de jeu / leurs écrans dédiés ; leur raccord éventuel au profil de progression Coach doit être défini champ par champ pour ne pas inventer des mesures ou écraser des confirmations. Le recalcul des objectifs après capture est déjà déclenché. Tests non exécutés ; aucun workflow ni APK.


## Mise à jour — protection de la fiche héros pendant les captures (20 décembre 2026)

Commit `b181152` : le rapprochement du roster héros n'utilise plus une simple map basée sur le nom en minuscules.

- Identité normalisée (accents, casse et ponctuation) pour éviter les doublons évidents.
- Une nouvelle ligne OCR incertaine ne remplace plus une fiche déjà vérifiée.
- Une capture validée peut actualiser le niveau et enrichir la fiche sans effacer les champs absents de la capture.
- Les compétences sont fusionnées séparément ; une compétence incertaine ne remplace pas une compétence déjà vérifiée.
- Trois tests ciblent la conservation des données vérifiées, l'enrichissement et les alias.

Le Coach tactique reçoit déjà le roster héros/robots et la puissance depuis le profil de jeu via l'écran Conseils. Ces données ne sont donc pas recopiées artificiellement dans le profil du calculateur de bâtiments. Le rapprochement des robots possède déjà une fusion dédiée et des tests OCR/identité.

**À vérifier ensuite :** le cycle complet d'actualisation des héros et robots après capture, les conflits de niveaux/compétences et la cohérence des données affichées dans les conseils. Tests non exécutés ; aucun workflow ni APK.


## Mise à jour — protection de la puissance et audit du profil tactique (20 décembre 2026)

Commit `62007b9` : la puissance du joueur ne peut plus être remplacée par une lecture OCR explicitement incertaine après une lecture vérifiée. Une capture fiable actualise la valeur totale ; les champs optionnels non présents sur l'écran (comme le niveau QG) sont conservés. Une puissance numérique non reconnue reste inconnue : l'ancienne valeur numérique n'est pas réutilisée avec un nouveau texte, afin d'éviter une paire texte/chiffre incohérente.

Deux tests ciblent la conservation d'une puissance vérifiée et l'actualisation d'une capture fiable. Le merge des héros est protégé par le commit `d4b18e2` et ses trois tests.

Le Coach tactique lit déjà directement `heroes`, `robots` et `currentPower` du profil de jeu. Le profil de progression bâtiment n'est pas utilisé comme deuxième source de ces données. La puissance, les héros et les robots restent donc séparés du calculateur de stocks/niveaux, tout en étant accessibles aux conseils tactiques.

**Validation restante :** exécuter la suite de tests et lint lorsque les lots fonctionnels et visuels seront terminés ; contrôler les recommandations en situation réelle. Aucun workflow ni APK déclenché.


## Mise à jour — roster fiable transmis aux conseils après capture (20 décembre 2026)

Commit `6652c30` : après validation d'une capture, le rafraîchissement automatique des conseils tactiques utilise désormais `mergeHeroRecords` et `mergeRobotRecords` au lieu d'une déduplication simple par nom en minuscules.

- Les alias normalisés ne sont pas transmis comme des doublons au Coach.
- Les valeurs et compétences déjà vérifiées gardent la priorité sur les lectures OCR incertaines.
- Les champs manquants dans la nouvelle capture restent conservés selon les règles de fusion dédiées.
- Le Coach tactique reçoit ainsi le même roster fusionné et protégé que l'écran de profil, plutôt qu'une liste recomposée différemment.

Aucun test n'a été exécuté pour ce commit. Suite complète, lint et validation sur appareil restent à faire après les lots fonctionnels et visuels. Aucun workflow ni APK lancé.


## Mise à jour — puissance protégée dans le rafraîchissement tactique (20 décembre 2026)

Commit `2191f46` : la demande de conseils déclenchée après une capture validée ne transmet plus directement le texte de puissance OCR entrant. Elle passe d'abord par `mergePowerMetric`, comme le profil affiché. Une lecture explicitement incertaine ne peut donc pas supplanter une puissance déjà vérifiée au moment de calculer les conseils. Une nouvelle lecture fiable reste utilisable ; si aucune puissance n'est disponible, le champ reste absent.

Aucun test exécuté pour ce changement. Aucun workflow ni APK lancé.


## Mise à jour — édition partielle d'un robot déjà vérifié (20 décembre 2026)

Commits `f0cacd2` et `ec8d577` : correction d'une régression dans `applyManualRobotEdit`. Lorsque l'utilisateur modifiait un robot déjà confirmé mais laissait décochée l'option « j'ai vérifié toutes les données », le robot entier était marqué incertain, même si ses compétences existantes étaient confirmées. Cela pouvait ensuite permettre à une capture OCR fiable de remplacer des champs qui avaient été validés auparavant.

Désormais, un robot déjà confirmé conserve son état confirmé lors d'une modification partielle si aucune nouvelle donnée incertaine n'est introduite. Les nouvelles compétences non vérifiées restent incertaines et déclenchent toujours l'alerte. Un test de non-régression couvre la modification du niveau d'un robot confirmé sans dégrader la compétence vérifiée.

Test ajouté mais non exécuté. Aucun workflow ni APK lancé.


## Mise à jour — contrôle des recommandations tactiques et des robots (20 décembre 2026)

Audit du parcours `GeminiAssistantRepository.fetchTacticalAdvice` et du garde-fou `constrainAdviceTargetsToOwnedRoster` : les héros cibles structurés étaient déjà filtrés par le roster actif, mais le champ `robotRecommande` n'était pas contrôlé. Un robot absent ou ambigu pouvait donc rester affiché comme recommandé.

Correctif ajouté sur `android/rebuild-from-main` :
- Le robot recommandé est maintenant rapproché de `robots` du profil actif avec l'identité canonique (accents, casse, alias).
- Un robot absent ou dont le nom correspond à plusieurs fiches est retiré de la recommandation et signalé dans la langue active.
- Un robot possédé dont la fiche ou les compétences sont incertaines reste affiché, mais avec un avertissement explicite.
- Les niveaux de compétence « Inconnu/Unknown » sont considérés comme non vérifiés, pour les robots comme pour les héros.
- Tests ajoutés pour robot absent, doublon ambigu, compétence inconnue et robot confirmé.

Limite conservée : le texte libre de synthèse/composition ne peut pas être filtré de façon sûre par simple correspondance de noms. Le backend doit continuer à recevoir le roster du profil actif ; l'UI doit afficher les avertissements de confiance. Les ratios de troupes ne sont pas déclarés optimaux par ce garde-fou et restent à valider selon le mode et les rapports en jeu.

Tests ajoutés mais non exécutés. Aucun workflow ni APK lancé.


## Mise à jour — audit des modes tactiques et localisation italienne (20 décembre 2026)

Contrôles du lot :
- La répartition des effectifs utilise des pourcentages entiers validés à 100 % et une allocation au plus grand reste ; les tests existants couvrent les petites marches et les capacités proches de la limite `Long`.
- Les ratios Cage (0/10/90, 1/9/90 conditionnel, 0/0/100) restent des candidats à comparer dans les rapports, pas une composition optimale garantie.
- Tumulte distingue les vagues ciblant les joueurs (7/14/17) et les tourelles (10/20), et n'annonce pas de ratio universel.
- Défaut corrigé : `AdviceMode.titleFor(IT)` renvoyait systématiquement le libellé anglais pour les sept événements. Chaque mode possède maintenant son titre italien.
- Test ajouté : aucun titre d'événement italien ne peut retomber sur le libellé anglais.

Limite à poursuivre : les textes libres de composition et les ratios structurés renvoyés par le backend restent des propositions ; les rapports de combat du joueur sont nécessaires pour confirmer les meilleurs ratios réels. Les entrées de rôle, position leader/participant et capacité de marche sont transmises à la requête Coach ; les recommandations doivent rester conditionnées à ces paramètres.

Tests non exécutés. Aucun workflow ni APK lancé.


## Mise à jour — validation des ratios tactiques affichés (20 décembre 2026)

Commit `ac11401` : un ratio structuré reçu du Coach est maintenant validé avant tout affichage. Les trois valeurs doivent être comprises entre 0 et 100 et leur somme doit être exactement 100. Si le ratio est invalide, l'interface masque les pourcentages et les effectifs calculés et affiche un avertissement localisé dans les sept langues actives. Le texte brut de ratio ne sert plus de contournement lorsqu'un ratio structuré est présent mais invalide. Un ratio valide reste utilisable pour calculer les effectifs à partir de la capacité de marche.

Aucun test automatisé ni workflow n'a été exécuté pour ce changement. Aucun APK n'a été construit.


## Mise à jour — annulation des demandes de conseils tactiques (20 décembre 2026)

Commit `a6c1746` : la requête Android vers `/api/advice` utilise désormais l'appel HTTP suspendu annulable déjà présent dans le dépôt. Si l'écran ou la coroutine est annulé, l'appel réseau est annulé et le mode de secours par guides Internet n'est pas lancé. L'annulation est propagée au lieu d'être convertie en erreur ordinaire dans le `Result`. Les erreurs réseau ordinaires continuent, elles, à pouvoir déclencher le mode de secours explicitement incertain.

Correction issue d'un audit statique ; aucun test automatisé, workflow ou APK n'a été exécuté/construit.


## Mise à jour — libellé du rôle dans le mode guides (20 décembre 2026)

Commit `671ef08` : la synthèse du mode de secours affichait auparavant le rôle du joueur avec son libellé français, même lorsque l'application était en anglais, allemand, turc, russe, chinois ou italien. Le libellé est maintenant localisé dans les sept langues actives pour les cinq rôles. Le champ `playerRoleLabel` envoyé au backend reste volontairement français et le code enum `playerRole` demeure transmis séparément pour conserver le contrat d'API.

Correction issue d'un audit statique ; aucun test automatisé ni workflow n'a été exécuté, aucun APK construit.


## Mise à jour — isolation des réponses tactiques entre profils (20 décembre 2026)

Commit `1e2deb3` : une demande de conseils tactiques pouvait se terminer après un changement de profil et afficher tardivement le résultat de l'ancien profil dans le profil nouvellement actif. Le retour des demandes manuelles et des rafraîchissements après capture est maintenant appliqué uniquement si l'identifiant du profil actif correspond toujours à celui capturé au lancement de la demande. Les erreurs tardives sont également ignorées pour ne pas polluer le profil suivant.

Correction issue d'un audit statique du cycle de vie des coroutines ; aucun test automatisé, workflow ou APK n'a été exécuté/construit.


## Mise à jour — réinitialisation du contexte tactique lors d'un changement de profil (20 décembre 2026)

Le changement de profil, la restauration d'une archive ZIP et la restauration d'un profil cloud réinitialisent maintenant le contexte temporaire du Coach tactique : mode Cage par défaut, position participant, capacité de marche vide, gorille non sélectionné et ancien résultat effacé. Ces sélections ne sont pas des données du joueur et ne doivent pas être réutilisées silencieusement pour le profil suivant.

Correction issue d'un audit statique ; aucun test automatisé ni workflow n'a été exécuté, aucun APK construit.


## Mise à jour — validation des paramètres envoyés au Coach tactique (20 décembre 2026)

Le dépôt Android normalise maintenant le contexte juste avant l'appel à l'API : la Cage n'accepte que les positions leader/participant ; le Tumulte n'accepte que garnison/renfort/tourelles ; la capacité de marche n'est envoyée que pour ces deux événements et si elle est strictement positive ; le nom du gorille n'est transmis que pour la Légion des gorilles, après suppression des espaces superflus. Les autres modes ne reçoivent plus de paramètres d'événement résiduels.

Un test unitaire dédié couvre ces règles. Le test a été ajouté mais n'a pas encore été exécuté ; aucun workflow ni APK n'a été lancé/construit.


## Mise à jour — transparence du mode guides de secours (20 décembre 2026)

Le mode de secours Internet du Coach affiche des guides documentaires et ne calcule pas une recommandation tactique personnalisée. Son avertissement localisé dans les sept langues précise maintenant que les héros, le rôle, la position dans l'événement et la capacité de marche ne sont pas évalués ; aucun classement personnalisé ni ratio/effectif propre à l'événement n'est calculé. Cela évite de confondre l'affichage du rôle choisi avec une analyse réellement adaptée à ce rôle.

Test unitaire ajouté pour vérifier que l'avertissement existe dans les sept langues actives. Test non exécuté ; aucun workflow ni APK lancé.


## Mise à jour — ratios de troupes non structurés (20 décembre 2026)

L'écran tactique ne présente plus un ratio textuel libre comme un ratio validé : lorsqu'aucun ratio structuré n'est fourni, le texte reçu est explicitement étiqueté « non vérifié » et un avertissement localisé précise qu'aucun effectif n'est calculé et qu'une vérification en jeu est nécessaire. Les ratios structurés continuent de passer par la validation stricte (trois valeurs entre 0 et 100, somme de 100) avant affichage et calcul des effectifs.

Test unitaire ajouté pour la présence de l'avertissement dans les sept langues. Test non exécuté ; aucun workflow ni APK lancé.


## Mise à jour — blocage des conseils texte ciblant un héros absent (20 décembre 2026)

Le garde-fou du roster filtrait déjà les cibles structurées, mais le texte libre d'une recommandation pouvait encore citer un héros absent ou ambigu. Désormais, lorsqu'une cible structurée est retirée, le détail libre de cette recommandation est remplacé par un message localisé indiquant qu'elle est masquée et que le roster doit être actualisé. Le titre reste disponible pour identifier la recommandation, mais aucun conseil opérationnel contenant la cible rejetée n'est affiché. Test de régression ajouté ; non exécuté.


## Mise à jour — blocage des recommandations de robots non fiables (20 décembre 2026)

Le contrôle du champ `robotRecommande` ne suffisait pas : le nom du robot pouvait encore apparaître dans la synthèse ou la composition libre. Désormais, si le robot est absent/ambigu du profil actif ou si sa fiche/une compétence n'est pas vérifiée, le nom recommandé est supprimé et les champs de synthèse/composition sont remplacés par un avertissement localisé. Deux tests de régression couvrent robot absent et compétences incertaines. Tests non exécutés.


## Mise à jour — puissance transmise au Coach tactique (20 décembre 2026)

Audit des deux parcours de demande de conseil : génération manuelle et actualisation après capture. Ils transmettaient auparavant `puissanceTotaleTexte` même lorsque le relevé de puissance était marqué incertain. Ajout de `trustedPowerText` : la puissance n'est désormais transmise au moteur tactique que si le relevé est non incertain et non vide. Les deux parcours utilisent ce contrôle. Trois cas de test couvrent puissance incertaine, valeur confirmée et valeur vide/absente. Tests non exécutés.


## Mise à jour — filtrage des fiches envoyées au moteur tactique (20 décembre 2026)

L'audit a révélé que le garde-fou après réponse ne suffisait pas : le backend recevait encore le roster complet, y compris les compétences OCR non confirmées. Les requêtes tactiques (API et fallback documentaire) transmettent désormais uniquement les héros et robots dont la fiche et toutes les compétences sont confirmées, avec niveaux renseignés et connus. Les données originales du profil ne sont ni supprimées ni modifiées ; le garde-fou après réponse continue de contrôler les cibles contre le roster complet. Deux tests de régression ajoutés. Tests non exécutés.


## Mise à jour — vérification exhaustive des répartitions de marche (20 décembre 2026)

Audit statique de `RallyTroopRatio.kt` et de l'écran tactique : les ratios structurés sont validés avant affichage ; les effectifs sont calculés en arithmétique entière `BigInteger`, puis répartis par plus grands restes avec priorité stable Boucliers/Bombardiers/Tireurs en cas d'égalité. Le total est conservé exactement, y compris pour `Long.MAX_VALUE`. Une capacité vide, invalide ou nulle ne produit pas d'effectifs affichés ; les valeurs négatives sont rejetées par le calcul.

Ajout d'un test exhaustif couvrant les 5 151 compositions de pourcentages valides et dix capacités limites (de 0 à `Long.MAX_VALUE`). Il vérifie le total exact et que chaque effectif est à moins d'une troupe de sa part théorique. Test ajouté mais non exécuté ; aucun workflow ni APK lancé/construit.


## Mise à jour — validation de la capacité de marche saisie (20 décembre 2026)

L'audit a relevé que le champ supprimait silencieusement les caractères non numériques et tronquait la saisie à 15 chiffres. Une entrée collée comme 1.5 pouvait ainsi devenir 15. Le champ conserve maintenant la saisie entière, utilise un clavier numérique et signale les valeurs invalides ; le calcul n'accepte qu'un entier positif strictement convertible en Long. Aucune décimale ou séparateur n'est réinterprété.

Tests ajoutés pour Long.MAX_VALUE, les saisies invalides et les dépassements de capacité. Tests non exécutés ; aucun workflow ni APK lancé/construit.


### Garde-fou supplémentaire sur les ratios textuels (20 décembre 2026)

Quand le Coach ne fournit pas de ratio structuré validable, l'écran affiche désormais un avertissement explicite même si le champ de ratio textuel est vide. Il précise que tout pourcentage ou effectif éventuellement présent dans la synthèse ou la composition reste non vérifié et qu'aucun effectif n'est calculé. Le ratio textuel, s'il existe, reste visible mais étiqueté comme non vérifié. L'avertissement est localisé dans les sept langues actives. Les ratios structurés continuent de passer par la validation stricte avant affichage ou calcul.


### Alignement des niveaux de compétences tactiques (20 décembre 2026)

Le contrôle Android des données transmises au Coach et le contrôle final des recommandations traitent désormais comme non confirmés les niveaux vides ou de remplacement (N/A, NA, -, tiret long, ?, Inconnu, Unknown). Cette règle s'applique aux compétences des héros et des robots ainsi qu'au niveau du robot. Elle évite qu'une valeur placeholder soit envoyée comme niveau exploitable ou qu'une recommandation soit présentée comme confirmée. Tests de non-régression ajoutés ; ils ne sont pas exécutés à ce stade.


### Correction des positions proposées selon l'événement (20 décembre 2026)

L'écran Coach n'affiche plus les choix génériques « leader / participant / solo » pour Crystal Clash, Sandsea Conquest, SvS et Gold Hunter : le modèle de requête ne consommait pas ces positions pour ces événements. La Cage conserve ses deux choix spécifiques (leader / participant) et le Tumulte conserve ses trois missions dédiées (ma garnison / renfort allié / tourelles). Cela évite de présenter des paramètres sans effet sur la requête tactique. Aucun test exécuté ; aucun workflow ni APK lancé.


## Mise à jour — cohérence de la position affichée entre Cage et Tumulte (20 décembre 2026)

Audit du changement d'événement : la valeur conservée dans l'écran pouvait provenir d'un autre mode. Par exemple, après Cage/Leader, le Tumulte ne sélectionnait visuellement aucune mission alors que la normalisation réseau retombait sur Renfort allié. Le problème inverse pouvait aussi laisser la Cage sans position sélectionnée après un passage par le Tumulte.

Ajout de `displayedTacticalEventPosition` : la position visuellement sélectionnée utilise maintenant le même repli que le contexte envoyé à l'API (Participant pour la Cage, Renfort allié pour le Tumulte lorsque la valeur précédente n'est pas valide). Les choix explicitement valides restent conservés quand on revient à un événement. Les autres événements n'affichent aucune position générique.

Quatre scénarios de régression sont couverts par le test UI ciblé. Tests non exécutés ; aucun workflow ni APK lancé.


### Audit complémentaire — neutralité du mode guides de secours
- Correction : la synthèse du mode guides Internet ne reprend plus le rôle sélectionné dans son titre. Ce mode ne compare pas le rôle, la position d'événement ni la capacité de marche ; l'affichage ne doit donc pas suggérer une personnalisation inexistante.
- L'avertissement localisé dans les 7 langues reste affiché et précise les limites du secours.
- Test de non-régression ajouté pour vérifier que la synthèse de secours reste neutre.
- Test non exécuté à ce stade ; aucun workflow lancé et aucun APK généré.


### Audit complémentaire — résultats périmés après changement d'événement
- Un résultat tactique n'est affiché que si son identifiant d'événement correspond au mode actuellement sélectionné.
- Après changement d'événement, l'ancien conseil, sa composition et ses effectifs sont masqués ; un message localisé demande de relancer le Coach.
- Test de non-régression ajouté pour la correspondance entre mode du résultat et mode sélectionné.
- Test non exécuté ; aucun workflow ni APK lancé.


## 21 décembre 2026 — rejet des réponses Coach devenues obsolètes

- Les requêtes manuelles et les actualisations automatiques après capture mémorisent désormais le contexte exact de départ : profil actif, événement, langue, rôle, position, capacité de marche et gorille sélectionné.
- À la réception, la réponse (ou l'erreur) n'est appliquée que si tous ces paramètres correspondent encore au contexte courant. Un changement pendant l'appel réseau ne peut donc plus réafficher un conseil calculé pour l'ancienne position, l'ancien événement ou un autre profil.
- Ajout de tests unitaires couvrant l'identité du contexte et les changements de position, événement, capacité, profil, rôle, langue et gorille.
- Tests non exécutés à ce stade ; aucun workflow lancé et aucun APK généré.


## 21 décembre 2026 — cohérence du Coach avec les données du profil

- Étendu le contexte anti-réponse-périmée aux instantanés du roster de héros, du roster de robots et de la puissance fiable. Une réponse en cours est rejetée si ces données changent avant son retour.
- Les changements manuels de rôle, de fiche héros ou de robots effacent aussi le conseil déjà affiché.
- Toute capture acceptée invalide le résultat précédent avant la nouvelle actualisation automatique.
- Tests ajoutés pour les changements de roster et de puissance.
- Tests non exécutés ; aucun workflow lancé et aucun APK généré.


### Audit complémentaire — texte libre des recommandations (21/12/2026)

- Les contrôles précédents validaient les cibles structurées, mais pouvaient laisser le nom d'un héros possédé avec compétences incertaines dans le titre ou le détail d'une carte.
- Les cartes concernées sont désormais neutralisées dans leurs champs visibles (titre et détail), en plus du marquage d'incertitude.
- Si un robot recommandé est absent, ambigu ou non vérifié, les cartes de recommandations sont également neutralisées : aucun nom de robot non fiable ne reste dans les titres, détails ou cibles.
- Deux tests de régression ajoutés dans TacticalAdviceRosterGuardTest.kt.
- Tests non exécutés : conformément à la consigne, aucun workflow ni APK intermédiaire n'est lancé avant la fin des corrections et la validation du visuel.


### Complément de contrôle — images des recommandations (21/12/2026)

- Les cartes neutralisées pour cible héros incertaine/absente ou robot non fiable ne conservent plus leur image distante : une vignette ne peut donc pas continuer à identifier visuellement une cible dont le texte a été masqué.
- Deux tests de régression ajoutés pour vérifier la suppression de ces images.
- Tests toujours non exécutés ; aucun workflow ni APK lancé.
