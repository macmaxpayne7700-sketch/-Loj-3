# Lot 417 — garde de transfert des captures et libellé de sauvegarde

Date : 2026-12-14  
Branche : `android/rebuild-from-main`

## Parcours vérifié

Le ZIP de profils contient les analyses déjà enregistrées et leurs images référencées. Il ne contient pas la file locale d'analyse, les captures encore présentes dans l'inbox MediaProjection, ni les entrées mises en quarantaine.

Le transfert est volontairement refusé lorsqu'une capture reste en attente, en erreur, en traitement, dans une inbox, ou lorsqu'une file/inbox est corrompue. Le contrôle porte sur les profils enregistrés, pas uniquement le profil actuellement affiché. Il est répété après l'ouverture du sélecteur système et sous le verrou de stockage avant l'export/import.

## Corrections intégrées

1. Le texte de confirmation de sauvegarde ne promet plus d'inclure indistinctement « les captures » : il précise désormais que le ZIP inclut les images des analyses déjà enregistrées.
2. Tests ajoutés pour les clés historiques singulières `pending_screen_capture_`, les valeurs d'inbox de type incorrect, et les files non résolues d'un profil inactif.

## Décision de sécurité

Ne pas exporter directement les URI locales ou le contenu de files en attente dans le ZIP existant : ces URI sont liées au stockage privé du téléphone et ne sont pas valides sur la tablette. Un futur format de transfert devra copier les images dans le ZIP avec profil propriétaire, identifiant stable, état de reprise, taille et empreinte, puis réconcilier la file à l'import sans relancer deux fois une analyse déjà terminée.

## Validation

Tests ajoutés mais non exécutés. Aucun lint, build Gradle, workflow Actions ou APK lancé.
Aucune donnée utilisateur modifiée et aucune intervention Supabase.
