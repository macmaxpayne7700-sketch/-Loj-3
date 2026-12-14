# Lots 355 à 359 — Coach de progression : provenance, coûts et prérequis

Branche : `android/rebuild-from-main`

Périmètre : audit statique du catalogue de progression, des tests associés et de son affichage dans `ProgressionCoachScreen`. Aucun build, test, lint, workflow Actions ou déploiement Supabase n'a été lancé.

## Lot 355 — provenance des coûts

- Les lignes du catalogue sont explicitement qualifiées `COMMUNITY_REFERENCE`.
- Chaque coût conserve une URL source ; chaque ligne expose source, date de contrôle et notes de prérequis.
- Le code ne prétend pas que ces valeurs sont vérifiées dans le client du joueur.
- Les tests vérifient cette provenance pour les catalogues couverts.

## Lot 356 — valeurs arrondies et niveaux incomplets

- Plusieurs catalogues s'arrêtent volontairement avant les niveaux où le wiki ne publie que des montants abrégés/arrondis.
- Les coûts non publiés ne sont pas interpolés.
- Les tests contrôlent notamment les limites du Gate, Kitchen, Cell, Factory, Utility Room, Guard Room, Inventory, Laundry, Playground et Shower Room.
- Point de vigilance : une absence de ligne signifie « coût non référencé ici », pas « coût nul » ni « bâtiment terminé ».

## Lot 357 — nature des prérequis

- Les prérequis du catalogue sont actuellement des `prerequisiteNotes` textuelles, pas des identifiants de dépendances dans `ProgressionStep.prerequisites`.
- Le test `laboratoryPrerequisiteNotesAreNotMisrepresentedAsCalculatedSteps` confirme ce choix.
- Le Coach ne bloque donc pas automatiquement une amélioration sur la base de ces notes ; il ne bloque que les dépendances formelles fournies au moteur.
- C'est une limite fonctionnelle connue, à conserver visible tant qu'un mapping fiable des bâtiments et niveaux n'est pas disponible.

## Lot 358 — présentation à l'écran

- `ProgressionCoachScreen` affiche les prérequis agrégés et les notes par ligne.
- Il affiche un avertissement indiquant que les coûts sont issus d'une référence communautaire et non d'un test en jeu.
- Les étapes bloquées par dépendances formelles ou cycles ont un statut distinct.
- La séparation entre notes descriptives et dépendances calculées doit être conservée dans les futurs écrans.

## Lot 359 — reste à faire avant validation métier

1. confronter les coûts et durées à des captures du jeu ou à des sources actualisées ;
2. faire confirmer les niveaux/prérequis par bâtiment et serveur/version de jeu ;
3. transformer les notes en dépendances calculées uniquement lorsque les liens sont documentés sans ambiguïté ;
4. ajouter des tests de bout en bout sur plusieurs objectifs et niveaux de départ ;
5. vérifier que le Coach ne présente jamais une donnée communautaire comme une certitude en jeu.

## État de validation

- Audit statique : effectué.
- Correction de code dans ce lot : aucune, car les prérequis textuels et la confiance communautaire sont déjà explicitement séparés.
- Tests : non exécutés.
- Build/APK : non lancés.
- `main` et Supabase : non modifiés.
