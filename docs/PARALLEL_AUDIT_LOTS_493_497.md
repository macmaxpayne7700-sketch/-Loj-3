# Lots 493 à 497 — langues, codes cadeaux et sûreté des données

Branche : `android/rebuild-from-main`
Base : `83f41317fc7ebfb5197ba7fe78b14ef75481c4f3`

## Lot 493 — aide de validation de date multilingue

**CORRIGÉ**
- Le champ date du journal SvS/événements avait un message d'aide uniquement en français, même lorsque l'application était réglée dans une autre langue.
- Le message « date valide » et le format attendu sont maintenant localisés dans les six langues réellement présentes dans `AppLanguage` : FR, EN, DE, TR, RU et ZH.
- Le format de stockage et la validation stricte restent inchangés : `AAAA-MM-JJ`.
- Aucun choix de langue supplémentaire n'a été ajouté artificiellement.

Commit : `6e083583`.

## Lot 494 — sources du catalogue de codes cadeaux

**AUDITÉ**
- Le dépôt interroge plusieurs catalogues communautaires en parallèle.
- Chaque source est plafonnée à 4 Mio, avec délais de connexion/lecture de 7 secondes.
- Les erreurs d'une source sont conservées dans `sourceErrors`; si toutes les sources échouent, le snapshot précédent est conservé plutôt que remplacé par une liste vide.
- Les codes extraits de pages communautaires ne constituent pas une validation officielle par le jeu.

**À FAIRE**
- Tester les réponses lentes, les réponses HTTP non 2xx, les pages trop volumineuses et l'échec simultané de toutes les sources.
- Évaluer une concurrence réseau plafonnée si le nombre de sources augmente.

## Lot 495 — statut et fraîcheur des codes

**RISQUE DOCUMENTÉ**
- Le dépôt fusionne les nouvelles observations avec le snapshot précédent ; une source indisponible ne doit donc pas être interprétée comme preuve d'expiration.
- Certaines entrées communautaires sont intégrées avec dates de publication/vérification fixes (notamment une vérification publiée au 01/11/2026). Ces dates deviennent rapidement obsolètes et ne prouvent pas qu'un code fonctionne encore aujourd'hui.
- Le statut doit rester distinct entre code listé par une communauté, code à vérifier et code confirmé par une véritable rédemption en jeu.

**À FAIRE**
- Ajouter une règle explicite de fraîcheur/ancienneté d'observation sans convertir automatiquement une absence de source en expiration.
- Ne pas présenter les récompenses ou la validité comme garanties sans confirmation en jeu.

## Lot 496 — gestion des erreurs et annulation

**AUDITÉ**
- Les téléchargements sont parallèles et chaque résultat est associé à son nom de source.
- Les exceptions de téléchargement sont capturées pour permettre aux autres sources de contribuer.
- Le comportement d'annulation coroutine et les erreurs fatales doivent être couverts par tests ; ne pas absorber une annulation comme une simple indisponibilité de source.

**À FAIRE**
- Ajouter des tests ciblés d'annulation et de propagation des erreurs fatales.
- Aucun changement réseau ni source distante effectué dans ce lot.

## Lot 497 — confidentialité et données joueur

**CONFIRMÉ**
- Les opérations de lecture du catalogue de codes ne nécessitent pas d'accéder au profil joueur, aux captures OCR, aux données Alliance ou aux sauvegardes.
- Aucune donnée joueur ne doit être envoyée aux sites communautaires.
- Aucune migration, donnée ou configuration Supabase n'a été modifiée.

## Bilan

- **CORRIGÉ :** message de validation des dates localisé dans les six langues de l'application.
- **AUDITÉ :** sources de codes cadeaux, plafonds de téléchargement, fusion des snapshots et traitement des erreurs.
- **À FAIRE :** tests réseau/annulation, règle de fraîcheur des codes et confirmation en jeu.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow Actions ou APK.
- **NON TOUCHÉ :** profils, captures, sauvegardes, comptes, données cloud, secrets, migrations distantes et sites sources.
- `main` intact ; lots K et N réservés à la validation finale/APK.
