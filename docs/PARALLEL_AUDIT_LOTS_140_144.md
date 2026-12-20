# Lots 140 à 144 — audit ciblé progression, édition héros et OCR

Branche contrôlée : `android/rebuild-from-main`. Audit en lecture seule des sources et tests existants. Aucun build, test, workflow Actions, déploiement Supabase ou APK lancé.

## Lot 140 — Couverture du catalogue de progression
**ÉTAT : AUDITÉ — PARTIEL, NON EXHAUSTIF.**
- Le catalogue contient des paliers détaillés pour laboratoire et Bureau du directeur jusqu'au niveau 30.
- D'autres bâtiments sont volontairement limités : cuisine, cellule, usine, salle utilitaire et salle de garde ne reprennent que les valeurs Cash non abrégées (niveaux 2 à 6) ; inventaire niveaux 2 à 7 ; portail niveaux 2 à 7.
- Le code documente explicitement l'exclusion des valeurs abrégées K/M plutôt que de les présenter comme exactes.
- Les lignes incluses portent `dataComplete = true` : cela décrit la ligne renseignée, pas l'exhaustivité de toute la progression du bâtiment. Risque d'interprétation si l'interface ne signale pas les niveaux absents.
- Les tests vérifient les plages et la provenance, mais ne prouvent pas que chaque bâtiment et chaque niveau du jeu est couvert.
**À FAIRE :** afficher la couverture par bâtiment/plage et distinguer « coût de ce palier complet » de « catalogue complet ».

## Lot 141 — Coûts Forticlad
**ÉTAT : AUDITÉ — COUVERTURE LIMITÉE.**
- `ForticladCostCatalog` contient 7 bâtiments, chacun avec 10 paliers et deux quantités numériques.
- Les tests contrôlent le nombre de bâtiments, l'unicité des identifiants, les dix valeurs positives/non négatives et plusieurs valeurs des paliers 9–10.
- La source est qualifiée d'estimation communautaire à confirmer en jeu ; le test de valeurs n'établit pas l'exactitude de toutes les valeurs.
- Aucun registre de version/date/source distinct par ligne n'est présent dans ce catalogue.
**À FAIRE :** joindre la provenance et la date de vérification aux tables, vérifier les 70 paliers dans le jeu ou avec un relevé fiable, et ne jamais transformer une estimation en coût garanti.

## Lot 142 — Édition manuelle des héros
**ÉTAT : CORRIGÉ DANS LE CODE — TESTS AJOUTÉS, NON EXÉCUTÉS.**
- La sauvegarde de l'éditeur recopie les champs modifiés, puis force systématiquement `incertain = false` et `raisonIncertitude = null`.
- Il n'existe pas dans ce dialogue de case de confirmation explicite comparable à celle de l'éditeur Robot.
- Conséquence : modifier seulement le rôle ou le niveau peut effacer l'avertissement d'incertitude d'autres champs OCR qui n'ont pas été vérifiés.
- Les tests actuels couvrent l'index, la collision de noms et les instantanés périmés, mais pas la conservation de l'incertitude.
**CORRECTION APPORTÉE :** l'éditeur affiche maintenant une confirmation explicite, décochée par défaut, traduite dans les six langues actives. Sans confirmation, l'incertitude existante et ses motifs sont conservés ; avec confirmation, les alertes du héros et de ses compétences sont levées. Deux tests de non-régression couvrent les deux chemins. Les tests restent à exécuter au lot K.

## Lot 143 — Incertitudes des compétences Robot
**ÉTAT : AUDITÉ — AFFICHAGE INCOMPLET, CONFIRMATION DU LOT 136.**
- L'écran Robot affiche l'incertitude globale du robot.
- Chaque compétence est affichée uniquement sous la forme nom/niveau ; ses indicateurs `incertain` et `raisonIncertitude` ne sont pas rendus dans la liste.
- L'éditeur permet une confirmation globale de toutes les données, mais l'utilisateur ne peut pas distinguer visuellement quelle compétence doit être vérifiée.
**À FAIRE :** afficher l'état et le motif sur chaque compétence, sans modifier automatiquement les données ni lever les alertes par simple ouverture/sauvegarde.

## Lot 144 — OCR local des robots
**ÉTAT : ABSENT CONFIRMÉ — CORROBORATION DU LOT 135.**
- `parseLocalOcrText` construit puissance, ressources et héros, puis utilise le classificateur d'écran multilingue.
- `LocalOcrExtraction` ne contient pas de liste de robots ; aucun `RobotRecord` n'est créé par ce parseur local.
- Le routage vers la catégorie « robots » ne signifie donc pas que nom, niveau, puissance, rareté et compétences sont extraits localement.
- Ne pas activer un parseur robot à base de regex sans corpus annoté, contrôle des portraits et tests anti-confusion.
**À FAIRE :** constituer un corpus anonymisé multi-langues, annoter chaque champ et les cas ambigus, puis développer le parseur avec seuils de confiance et validation humaine.

## Synthèse opérationnelle
1. Corriger la perte d'incertitude dans l'éditeur Héros (lot 142).
2. Rendre visibles les incertitudes compétence par compétence côté Robot (lot 143).
3. Rendre explicite la couverture partielle des coûts (lots 140–141).
4. Préparer le corpus avant tout parseur robot local (lot 144).

Aucun test/build/Actions n'a été exécuté. Aucun fichier de données utilisateur, secret, compte ou sauvegarde n'a été modifié. Lots K (validation finale) et N (APK final) restent réservés.