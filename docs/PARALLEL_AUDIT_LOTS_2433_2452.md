# Groupe de lots 2433–2452 — Coach IA : cohérence du brouillon d’objectif

## Périmètre audité

Ce groupe porte sur la saisie des objectifs du Coach de progression et la cohérence entre le domaine sélectionné, l’identifiant de cible et les niveaux saisis.

Contrôles couverts dans le groupe :
- 2433 : sélection du domaine de progression.
- 2434 : conservation du domaine sélectionné pendant la saisie.
- 2435 : identifiant de cible.
- 2436 : niveau actuel.
- 2437 : niveau cible.
- 2438 : validation du niveau cible supérieur au niveau actuel.
- 2439 : génération de l’identifiant d’objectif avec le domaine.
- 2440 : enregistrement des objectifs sur le profil actif.
- 2441 : mise à jour du niveau confirmé.
- 2442 : séparation des domaines bâtiment et héros.
- 2443 : séparation recherche et robots.
- 2444 : séparation noyaux robots et équipement.
- 2445 : séparation des troupes.
- 2446 : libellés des sept langues conservés.
- 2447 : contrôles de sauvegarde désactivés tant que le profil n’est pas chargé.
- 2448 : absence de modification des données cloud.
- 2449 : absence de changement de schéma.
- 2450 : test unitaire du changement de domaine.
- 2451 : documentation du comportement attendu.
- 2452 : validation différée au lot final.

## Défaut corrigé

Avant ce changement, changer le domaine (par exemple Bâtiment → Héros) laissait en place l’identifiant de cible et les deux niveaux saisis. Un brouillon de bâtiment pouvait donc être réutilisé involontairement pour créer un objectif dans un autre domaine.

Le sélecteur efface maintenant l’identifiant de cible, le niveau actuel et le niveau cible uniquement lorsqu’un autre domaine est sélectionné. Recliquer sur le domaine déjà actif ne détruit pas la saisie en cours. L’utilisateur doit renseigner une cible et des niveaux adaptés au nouveau domaine.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionCoach.kt` : règle pure `shouldResetProgressionTargetInputs`.
- `android/app/src/main/java/com/landsofjail/assistant/ui/ProgressionCoachScreen.kt` : effacement du brouillon au changement de domaine.
- `android/app/src/test/java/com/landsofjail/assistant/model/ProgressionCoachTest.kt` : tests du changement de domaine et du maintien de la saisie si le domaine reste identique.

## Validation

- Tests ajoutés, **non exécutés** conformément à la consigne de différer la validation globale.
- Aucun build, lint, workflow GitHub Actions ou APK lancé.
- Aucune donnée utilisateur, sauvegarde locale ou donnée Supabase modifiée.
- Aucun changement de `main`.

## À valider au lot final

Vérifier sur appareil que le changement de domaine efface visiblement les trois champs, que le domaine actif reste sélectionné et que l’enregistrement d’un objectif utilise bien le domaine et la cible affichés.
