# Audit parallèle — lots 1293 à 1312

## Correction métier : nom du Coach lié à l'alliance choisie
Le titre de l'en-tête du tableau de bord ne doit pas être fixé à « YRo Coach ». Il dépend du nom d'alliance choisi pour le profil actif lors de l'inscription/configuration.

## Implémentation
- Le tableau de bord reçoit désormais `allianceWorkspace.allianceName` depuis le profil actif.
- Le titre est construit par `dashboardCoachTitle(allianceName)` : « YRo » devient « YRo Coach », « Wolf » devient « Wolf Coach », etc.
- Les espaces superflus sont supprimés avant l'affichage.
- Si aucun nom d'alliance n'est encore renseigné, l'application affiche simplement « Coach » : elle n'invente pas « YRo » ni un autre nom.
- Comme le nom vient de l'espace alliance du profil actif, le titre suit le profil sélectionné et les changements enregistrés dans cet espace.

## Tests ajoutés
- Plusieurs noms d'alliance (YRo, Wolf, ABC).
- Suppression des espaces avant/après.
- Valeur vide ou composée d'espaces : retour à « Coach ».

## Validation différée
- Tests ajoutés, non exécutés.
- Aucun build, Lint, test global, APK ou workflow Actions lancé.
- Aucune donnée de profil, d'alliance ou de sauvegarde modifiée par ce chantier.
- Changements sur `android/rebuild-from-main` uniquement ; `main` reste intacte.
