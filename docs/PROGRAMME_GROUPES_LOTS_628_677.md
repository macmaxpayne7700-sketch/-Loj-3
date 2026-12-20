# Programme étendu — groupes 628 à 677

Branche cible : `android/rebuild-from-main`
Référence de départ : commit `2fb76867271ea4e10903924900ba7db58ef84590`.
Ce document organise la prochaine série en **10 groupes parallèles de 5 lots (50 lots)**. Il s'agit d'un plan de travail, pas d'une déclaration d'exécution. Chaque lot ne passera à FAIT qu'après inspection du code, correction/test écrit si utile, preuve GitHub et mise à jour de l'issue #5.

## Groupe A — OCR robots et fiabilité de l'identification (628–632)
- 628 : cartographier le chemin capture → prétraitement → OCR → RobotRecord.
- 629 : vérifier l'isolation des cartes et empêcher le mélange de deux robots.
- 630 : vérifier champs nom/niveau/puissance/rareté/bonus/compétences et leur provenance.
- 631 : auditer matcher portrait, seuils, ambiguïtés et catalogue de modèles vérifiés.
- 632 : inventorier les jeux d'essai annotés manquants ; ne pas inventer de corpus ni de valeurs.

## Groupe B — Alliance et cohérence des adhésions (633–637)
- 633 : cycle de demande d'adhésion, approbation, refus et annulation.
- 634 : identité du compte et de l'alliance lors des opérations asynchrones.
- 635 : départ, exclusion et suppression de membre ; atomicité et droits.
- 636 : succession R5, transfert de rang et concurrence entre officiers.
- 637 : notifications, visibilité, récupération après réinstallation et tests de régression.

## Groupe C — Coach, ressources et progression (638–642)
- 638 : inventaire des ressources par profil et validation des quantités.
- 639 : provenance des coûts (jeu vérifié / communauté / inconnu) et absence d'estimations.
- 640 : prérequis, cycles, étapes bloquées et durée de progression.
- 641 : objectifs automatiques, préparation SvS et cohérence des recommandations.
- 642 : couverture des bâtiments, laboratoires, robots, équipements, troupes et événements.

## Groupe D — Captures, boîte de réception et analyses (643–647)
- 643 : cycle de vie MediaProjection et consentement explicite.
- 644 : attribution stricte au profil source et refus des identifiants absents.
- 645 : staging durable, inbox partagée, retry et redémarrage du processus.
- 646 : nettoyage des sources temporaires uniquement après copie durable vérifiée.
- 647 : non-régression des captures récentes, référencées, corrompues et en quarantaine.

## Groupe E — Interface, fonctionnalités et langues (648–652)
- 648 : tableau de bord et navigation vers chaque fonctionnalité.
- 649 : présentation/édition manuelle héros et robots ; conservation des champs inconnus.
- 650 : ressources, icônes, objectifs et préparation SvS.
- 651 : Paramètres, Idées, Codes, déconnexion et liens externes autorisés.
- 652 : matrice réelle de traduction et langues OCR distinctes des langues UI.

## Groupe F — Authentification et sécurité Supabase (653–657)
- 653 : cycle session, renouvellement, déconnexion et verrous concurrents.
- 654 : identité de compte sur requêtes, réponses tardives et pagination.
- 655 : politiques RLS et fonctions Alliance — audit statique local, sans migration distante.
- 656 : secrets, jetons FCM et stockage Keystore ; aucune fuite dans export ou logs.
- 657 : matrice erreurs réseau, compte changé, session expirée et reprise sûre.

## Groupe G — Archives, cloud et restauration (658–662)
- 658 : inventaire exact des données incluses dans ZIP et données exclues.
- 659 : limites physiques ZIP, chemins, doublons, empreintes et rollback.
- 660 : checkpoint TUS, offset, finalisation, historique et interruption.
- 661 : téléchargement cloud, compte propriétaire, cache temporaire et import protégé.
- 662 : parité ZIP/cloud et différences documentées (images, captures, routines, Coach).

## Groupe H — Stabilité Android et cycle de vie (663–667)
- 663 : permissions Usage Access, overlay et états refusés/révoqués.
- 664 : services au premier plan, notifications et conformité MediaProjection.
- 665 : démarrage à froid, rotation, arrière-plan, arrêt système et reprise.
- 666 : mémoire, images volumineuses, erreurs OCR et annulation coroutine.
- 667 : manifest, sauvegarde Android, stockage privé et compatibilité versions Android.

## Groupe I — Réconciliation des dépôts et migrations (668–672)
- 668 : comparer les fonctionnalités historiques des deux dépôts sans merge direct.
- 669 : comparer les branches historiques et identifier doublons/variantes.
- 670 : classifier chaque élément : porté, remplacé, absent, incompatible ou à retirer.
- 671 : rapprocher migrations locales et historique Supabase sans exécuter de push.
- 672 : mettre à jour l'index de parité dans le registre maître.

## Groupe J — Préparation de validation finale (673–677)
- 673 : matrice de tests unitaires/Robolectric à exécuter ultérieurement.
- 674 : scénarios instrumentés Android et tests de panne à ajouter.
- 675 : scénario complet téléphone → cloud → tablette avec inventaire des données.
- 676 : contrôles signature, versionCode, installation en mise à jour et non-régression.
- 677 : critères de feu vert K/N ; APK unique uniquement après validation et autorisation de la phase finale.

## Règles d'exécution
- Les groupes sont parallélisés au niveau de l'audit et des fichiers indépendants ; aucune édition concurrente du même fichier.
- Chaque lot sera qualifié : **FAIT**, **CODE PRÉSENT**, **TEST ÉCRIT NON EXÉCUTÉ**, **AUDITÉ NON MODIFIÉ**, **À FAIRE** ou **BLOQUÉ**.
- Aucune donnée joueur, capture, archive cloud, compte ou secret ne sera supprimé pour accélérer l'audit.
- Aucun test/build/lint/Actions/APK avant la phase finale K/N.
- Aucun changement Supabase distant pendant ces lots sans plan de migration précis, contrôle d'impact et feu vert explicite.
- L'issue #5 reste le seul registre de suivi actif.
