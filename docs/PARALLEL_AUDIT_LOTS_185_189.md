# Lots 185–189 — Coach, transfert, OCR, FCM et Alliance

Branche de travail : android/rebuild-from-main. Contrôles statiques et correction ciblée. Aucun test, build, workflow Actions ou APK exécuté.

## Lot 185 — Coach de progression : prérequis réellement bloquants
- BUG CONFIRMÉ ET CORRIGÉ DANS LE CODE : le calculateur traitait auparavant un prérequis absent comme satisfait pendant le tri topologique. Une étape dépendante pouvait donc apparaître dans l'ordre des étapes sans signalement visible.
- FAIT / CODE : les prérequis doivent maintenant exister dans le plan et être déjà ordonnés avant de débloquer une étape.
- FAIT / CODE : distinction entre les nœuds appartenant réellement à un cycle et les étapes en aval simplement bloquées par ce cycle ou par un prérequis absent.
- FAIT / UI : les étapes bloquées ou cycliques portent un avertissement visible dans le Coach, traduit dans les six langues actives.
- FAIT / TESTS ÉCRITS, NON EXÉCUTÉS : couverture d'un prérequis absent et d'une étape aval bloquée par un cycle sans la classer à tort comme membre du cycle.
- Fichiers : ProgressionCoach.kt, ProgressionCoachScreen.kt, ProgressionCoachTest.kt.
- À FAIRE : exécuter les tests unitaires et vérifier l'écran sur appareil avant validation.

## Lot 186 — transfert ZIP téléphone → tablette
- AUDITÉ NON MODIFIÉ : l'export construit encore les octets du profil, les octets des images et une map d'entrées ZIP en mémoire avant de produire l'archive privée. L'import conserve également des entrées en mémoire pendant les contrôles.
- GARDE-FOUS EXISTANTS CONFIRMÉS : plafond physique 160 Mio, manifeste 1 Mio, profils 16 Mio, images 32 Mio par entrée, limite de profils/captures, SHA-256, validation des chemins et des doublons, préparation temporaire avant publication.
- RISQUE RESTANT : pression mémoire sur appareils modestes, particulièrement lorsque les images et les entrées sont simultanément conservées. La limite d'archive n'est pas une garantie de faible pic RAM.
- À FAIRE : pipeline ZIP streaming vers fichier temporaire, validation complète du manifeste et de tous les checksums avant toute publication, import sans fusion partielle et tests de coupure du processus. Ne pas réduire les contrôles de sécurité pour gagner de la mémoire.
- AUCUNE DONNÉE DE SAUVEGARDE MODIFIÉE.

## Lot 187 — OCR local des robots
- AUDITÉ NON MODIFIÉ : LocalOcrExtraction expose puissance, ressources, héros et éléments incertains, mais aucun champ de robots. Le parseur local ne crée pas de RobotRecord.
- CONFIRMÉ : la classification d'écran sait reconnaître une catégorie Robot, ce qui ne signifie pas que les statistiques du robot sont extraites.
- À FAIRE / BLOQUÉ PAR LES DONNÉES : corpus anonymisé et annoté nécessaire avant de développer un parseur de nom, niveau, puissance, rareté, bonus et compétences. Éviter les regex spéculatives qui pourraient écraser les données confirmées.
- La saisie manuelle et les protections d'incertitude Robot restent disponibles ; aucun enregistrement Robot n'a été modifié.

## Lot 188 — FCM et changement de compte
- AUDITÉ : le filtre local exige permission de notification, compte actif, destinataire identique et identifiant de message. Le sign-out prend les verrous FCM puis session et tente de désinscrire l'ancien jeton avant d'effacer la session locale.
- RISQUE NON ÉLIMINÉ PAR UN AUDIT STATIQUE : réception d'une notification juste avant/après un changement de compte, rafraîchissement de session simultané et chargement de la boîte de réception après le changement.
- À FAIRE : tests instrumentés sur deux comptes du même appareil, jeton conservé/réenregistré, notification retardée, compte changé entre réception et ouverture, et absence de fuite du texte privé.
- AUCUNE NOTIFICATION NI AUCUN JETON MODIFIÉ.

## Lot 189 — départ volontaire et exclusion Alliance
- AUDITÉ NON MODIFIÉ : le bouton existant retire un membre du roster local uniquement. Aucun RPC Android de départ volontaire ou d'exclusion cloud n'a été identifié dans les fichiers contrôlés.
- À FAIRE : RPC transactionnels séparés, autorisations explicites R4/R5, protection du dernier R5 et transfert préalable, revalidation du rang sous verrou, comportement des demandes/invitations en attente, historique des notifications et tests de concurrence.
- DÉCISION DE SÉCURITÉ : ne pas exposer une suppression REST directe ni confondre retrait du roster local et départ cloud.

## Commits
- ProgressionCoach.kt : 93b4b96
- ProgressionCoachScreen.kt : 2cfea38
- ProgressionCoachTest.kt : 6a8e7cb

## Bilan
- FAIT / CODE ÉCRIT : correction du blocage des prérequis dans le Coach.
- FAIT / TESTS ÉCRITS NON EXÉCUTÉS : tests ciblés sur prérequis manquant et cycle avec étape aval.
- AUDITÉ NON MODIFIÉ : transfert ZIP, OCR robot local, FCM, départ/exclusion Alliance.
- À FAIRE : tests, streaming ZIP, corpus OCR annoté, tests appareil FCM, règles et RPC de départ Alliance.
- Aucun test, compilation, build, workflow Actions ou APK lancé.
- Aucune migration Supabase appliquée et aucune donnée distante ou locale du joueur modifiée.
- La branche main et les branches historiques restent intactes.
