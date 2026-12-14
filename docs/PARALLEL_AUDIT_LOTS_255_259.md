# Lots 255 à 259 — objectifs automatiques et conseils de dépenses

Branche : `android/rebuild-from-main`
HEAD de départ : `f44cc793cf80a3c47a9b5373a9dac458a677eba7`
Fichiers contrôlés : `ProgressionCoachScreen.kt`, `ProgressionCoach.kt`, `ProgressionPlayerProfile.kt`, `ResourcesScreen.kt`.
Audit statique ; aucun code ou test modifié/exécuté.

## Lot 255 — objectifs du Coach
**ÉTAT : OBJECTIFS MANUELS PRÉSENTS ; GÉNÉRATION AUTOMATIQUE NON DÉMONTRÉE.**

Le Coach permet de créer un objectif, de choisir un objectif principal et d'éviter une sélection arbitraire quand plusieurs objectifs bâtiment sont en concurrence. Le niveau courant peut être inconnu et doit être confirmé.

**À FAIRE :** proposer des objectifs automatiques uniquement à partir de données confirmées (niveau actuel, inventaire, disponibilité catalogue, priorités de l'utilisateur) et les présenter comme propositions à accepter, jamais comme décisions silencieuses.

## Lot 256 — conseils de dépenses et d'économies
**ÉTAT : CALCUL DES COÛTS PRÉSENT ; PLAN DE DÉPENSES ABSENT DE L'ÉCRAN EXAMINÉ.**

Le Coach calcule les coûts par étape, stocks confirmés, manques et durées connues. Il affiche les sources communautaires et les stocks inconnus. Le texte SvS conseille de conserver accélérations/éclats pour les jours de points, mais ce conseil reste statique.

**À FAIRE :** construire un plan d'épargne/dépenses à partir des événements, dates confirmées, objectifs principaux et coûts sourcés. Ne jamais recommander une dépense sur un stock OCR incertain ou un coût inconnu. Indiquer clairement les ressources à conserver et la raison.

## Lot 257 — sources gratuites et recommandations de farm
**ÉTAT : FONCTION DE MODÈLE PRÉSENTE, UTILISATION UI NON REPÉRÉE.**

`ProgressionCoach.freeSourceAdvice(resourceId, unlockedSources)` existe dans le modèle. Aucun appel à cette fonction n'a été repéré dans `ProgressionCoachScreen.kt` lors de l'audit.

**À FAIRE :** vérifier si une autre couche l'utilise ; sinon l'intégrer à l'écran avec sources réellement débloquées par le profil et références vérifiables. Ne pas afficher comme disponible une source de farm dont le prérequis n'est pas confirmé.

## Lot 258 — stocks et observations
**ÉTAT : FUSION PRUDENTE PRÉSENTE.**

Le Coach synchronise les captures de ressources, normalise les identifiants, conserve les observations incertaines séparément et n'utilise que les stocks confirmés dans les calculs. Le modèle garde les horodatages et permet de distinguer la dernière observation incertaine d'une quantité confirmée plus ancienne.

**À VALIDER :** tests de capture répétée, alias, valeurs abrégées, changement de profil et retour arrière après import. Vérifier qu'une capture partielle ne fait jamais baisser artificiellement un stock confirmé.

## Lot 259 — priorisation du Coach
**ÉTAT : À CONSTRUIRE APRÈS COUVERTURE DU CATALOGUE.**

Aucun moteur de priorisation global n'a été identifié pour arbitrer simultanément bâtiments, recherches, héros, robots, troupes, événements et dépenses. Le calculateur actuel répond surtout à un objectif bâtiment sélectionné.

**À FAIRE :** définir un score explicable basé sur objectif choisi, prérequis, temps, coûts connus, stock confirmé, fenêtre événementielle et rôle du joueur. Afficher les raisons, les données manquantes et les alternatives. L'utilisateur garde le dernier mot.

## Prochaine vague
- 260–264 : tests de panne et validation Android, sans déclencher le workflow final.
- 265–269 : navigation globale, logout, changement de profil/compte et sauvegarde.
- 270–274 : récapitulatif des blocages de priorité 0 et préparation de la validation téléphone→tablette.

Aucune donnée joueur modifiée, aucun test/build/Actions/APK. `main` intacte. Lots K et N réservés à la fin.
