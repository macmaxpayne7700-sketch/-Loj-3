# Lots 483 à 487 — reprise TUS et protection du transfert

Branche : `android/rebuild-from-main`
Base : `c40d079678a68ec2795054c00f4fb5d39550a50f`

## Lot 483 — réconciliation de l'offset TUS

**CORRECTION INTÉGRÉE**
- Le client interroge le serveur après une réponse PATCH ambiguë ou une erreur réseau.
- L'ancien contrôle acceptait tout offset compris entre l'offset courant et la taille totale du ZIP.
- Un offset supérieur à la fin du bloc courant pouvait donc être accepté et faire sauter des octets que ce client n'avait jamais confirmés.
- Ajout de `isTusOffsetReconciliable` : l'offset serveur doit rester dans l'intervalle du bloc actuellement envoyé, sans dépasser la taille totale.
- Les deux chemins de réconciliation (réponse HTTP non réussie et exception réseau) utilisent maintenant le même contrôle.

Commits :
- `bd41a075` — fonction de validation pure.
- `b675ceb1` — application aux deux chemins TUS.
- `e2b36796` — tests unitaires écrits.

## Lot 484 — tests de la reprise TUS

**ÉCRIT — NON EXÉCUTÉ**
- Tests du cas où le serveur n'a reçu aucun octet.
- Tests d'un avancement partiel et d'un bloc complet.
- Tests du rejet d'un saut au-delà du bloc courant.
- Tests des bornes invalides, de la taille nulle et d'un bloc qui dépasserait la taille totale.
- Aucun test n'a été exécuté, conformément à la réserve de quota avant la validation finale.

**À FAIRE**
- Tests d'intégration avec serveur TUS simulé : réponse perdue après réception complète, réponse perdue après réception partielle, offset serveur incohérent, URL expirée, 401/403 et panne réseau.
- Vérifier les points d'arrêt après sauvegarde du checkpoint et après finalisation serveur.

## Lot 485 — archive ZIP et captures en attente

**AUDITÉ — LIMITE CONFIRMÉE**
- Le ZIP exporte les images référencées par les analyses déjà présentes dans les profils.
- L'inbox de partage et la file d'analyse en attente ne sont pas un historique d'images garanti par l'archive.
- Une capture peut donc être encore sur le téléphone sans être référencée par une analyse exportée.

**MESURE OPÉRATIONNELLE**
- Avant transfert définitif : terminer ou traiter les analyses en attente, vérifier que les captures voulues sont rattachées au profil, puis produire et vérifier le ZIP.
- Garder le téléphone source et ses fichiers jusqu'à ouverture des images restaurées sur la tablette.
- Aucune suppression automatique ni purge supplémentaire ajoutée.

## Lot 486 — restauration cloud d'une ancienne ligne

**AUDITÉ — DÉCISION NON PRISE**
- Le payload cloud moderne contient une progression Coach facultative.
- Les anciennes lignes cloud ne contiennent que le profil joueur.
- Le callback de restauration reçoit explicitement `ProgressionPlayerProfile?`; une valeur nulle ne peut pas être assimilée à une progression vide confirmée.
- Il faut définir le comportement lorsqu'une tablette possède déjà une progression locale : conserver avec avertissement, ou remplacer après confirmation et snapshot de sécurité.

**BLOQUÉ**
- Pas de changement automatique du comportement tant que la règle de restauration et les tests de non-écrasement ne sont pas validés. Cela évite de fusionner ou d'effacer silencieusement les données locales.

## Lot 487 — Alliance et langues

**ÉTAT CONFIRMÉ**
- Départ volontaire et exclusion cloud toujours absents des APIs/RPC examinées ; la conception doit précéder le code.
- La sélection globale de langue reste FR/EN/DE/TR/RU/ZH ; IT/JA/KO sont utilisées dans certains textes ou routages OCR, mais ne sont pas encore des langues complètes sélectionnables.
- Aucun changement de permissions Alliance, de migration ou de configuration distante effectué.

## Bilan

- **CORRIGÉ :** offset TUS serveur désormais borné au bloc actif, pour éviter de sauter des octets non confirmés.
- **TESTS ÉCRITS :** couverture unitaire de la validation de l'offset ; non exécutés.
- **AUDITÉ :** périmètre des captures incluses dans le ZIP et comportement des anciennes lignes cloud.
- **BLOQUÉ :** politique de restauration d'une ancienne ligne sans progression, règles de départ/exclusion Alliance, traduction complète IT/JA/KO.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON TOUCHÉ :** données locales/cloud, profils, captures, secrets, migrations appliquées et projet Supabase.
- `main` intact ; lots K et N réservés à la validation finale et à la génération APK.
