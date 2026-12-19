# Objectifs automatiques du Coach — audit et critères

Date : 19 décembre 2026  
Branche : `android/rebuild-from-main`

## Constat actuel

L'écran `ProgressionCoachScreen` est bien accessible depuis `Ressources → Coach` (`ResourcesScreen.kt`, sous-onglet `ResourceSubTab.COACH`). Il ne faut donc pas le présenter comme absent de la navigation. Le Coach synchronise automatiquement les stocks reconnus du profil actif et calcule des suggestions de prochains niveaux de bâtiments via `suggestNextBuildingObjectives(profile)`. Ces suggestions restent toutefois à valider manuellement avec un bouton ; elles ne sont pas encore converties automatiquement en objectifs actifs. Les trois objectifs personnels de `Ressources → Objectifs` restent une saisie distincte. Le tableau de bord ne présente pas encore les objectifs prioritaires du Coach.

## Comportement attendu

Le Coach doit générer des objectifs à partir des données réellement connues du profil actif, et non de valeurs génériques :

- puissance du joueur, seulement si l'OCR ou la saisie est suffisamment fiable ;
- ressources disponibles et besoins calculés ;
- bâtiments et niveaux enregistrés ;
- héros possédés, niveaux, étoiles et compétences ;
- robots identifiés et niveau de confiance ;
- progression des événements et tâches réellement suivies ;
- capacité de marche et effectifs connus, si ces données sont disponibles.

Chaque objectif doit inclure : priorité, raison, données utilisées, progression actuelle, cible, échéance éventuelle, date de calcul et confiance. Les objectifs incertains doivent rester en attente de confirmation plutôt que d'afficher une fausse progression.

## Cycle de mise à jour

1. Recalculer après une capture validée, une modification du profil ou une synchronisation réussie.
2. Ne pas écraser une correction manuelle sans conserver l'origine et l'historique.
3. Dédupliquer les objectifs équivalents, même si les libellés de ressources diffèrent selon la langue.
4. Si les données sont insuffisantes, expliquer ce qui manque et proposer une capture ou une saisie ciblée.
5. Le Coach doit expliquer pourquoi un objectif est prioritaire et ce qui débloque la prochaine étape.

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
- Changement de profil actif : objectifs isolés par profil, sans fuite entre comptes.
- Hors ligne : dernière génération connue clairement datée, pas de fausse synchronisation.
- Sept langues actives : libellés, états, raisons et erreurs traduits.
- Vérification sur appareil avant APK final.

## Statut

Document de cadrage et d'acceptation. Le Coach de progression, la synchronisation automatique des stocks et les suggestions automatiques de bâtiments existent déjà dans le sous-onglet Ressources → Coach. En revanche, la création automatique des objectifs actifs, leur priorisation transversale à partir des données fiables (puissance, héros, robots, événements, troupes), leur affichage sur le tableau de bord, les tests d'intégration et la validation sur appareil restent à faire.
