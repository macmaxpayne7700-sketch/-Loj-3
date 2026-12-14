# Audit parallèle — lots 195 à 199

Branche examinée : `android/rebuild-from-main`
Périmètre : moteur de progression, conseils tactiques Cage/Tumulte et pipeline OCR local.
Aucun fichier fonctionnel modifié. Aucun test, build, workflow GitHub Actions ou APK lancé.

## Lot 195 — moteur de progression et calcul des ressources

**AUDITÉ — GARDE-FOUS PRÉSENTS**

- Le calcul impose des identifiants d'étape uniques, un ordre topologique stable, et ne considère pas un prérequis absent comme satisfait.
- Les cycles sont distingués des étapes seulement bloquées en aval. Les étapes non résolues restent visibles et les durées globales deviennent inconnues si le graphe est incomplet.
- Les coûts `NEEDS_CONFIRMATION` sont exclus ; les stocks OCR incertains ne remplacent pas les stocks confirmés ; des observations confirmées contradictoires au même horodatage rendent le stock inconnu.
- Les totaux saturent à `Long.MAX_VALUE` au lieu de déborder.
- **À FAIRE :** tests supplémentaires sur grands graphes, dépendances multiples et collisions de stocks après fusion multi-profils ; compléter les coûts dont la provenance ou la couverture des niveaux reste incertaine.

## Lot 196 — Trial Cage : chef et participant

**AUDITÉ — CONSEILS PRUDENTS, OPTIMISATION PERSONNALISÉE INCOMPLÈTE**

- Les conseils distinguent le chef (trois héros et compétences de guerre) du participant (premier héros et contrôle du Rally Bonus).
- Les ratios 0/10/90, 1/9/90 avec Ada sous condition et 0/0/100 sont explicitement présentés comme candidats à vérifier, pas comme optimum garanti.
- Les tests vérifient les rôles et les ratios candidats dans les six langues actives.
- **À FAIRE :** relier les recommandations aux héros réellement possédés, niveaux/compétences confirmés, capacité de marche et rapports de combat. La condition Ada doit être validée par la compétence de guerre exacte et son niveau, pas par un simple nom ou texte approximatif.

## Lot 197 — Tumulte : défense, renfort et tourelles

**AUDITÉ — RÈGLES DE BASE PRÉSENTES, RATIOS NON CONFIRMÉS**

- Les conseils séparent garnison personnelle, renfort d'un allié et défense des deux tourelles.
- Les vagues joueurs et tourelles sont distinguées ; Minyeon/Taehun sont indiqués comme candidats avec vérification du niveau et du rapport.
- Le texte indique explicitement qu'aucun ratio universel de troupes n'est confirmé.
- **À FAIRE :** produire des recommandations séparées par rôle à partir des effectifs, héros/compétences confirmés et rapports anonymisés. Ne pas inventer un ratio universel.

## Lot 198 — OCR local des robots

**ABSENT — BLOQUÉ PAR LES DONNÉES DE RÉFÉRENCE**

- `LocalOcrExtraction` contient puissance, ressources, héros et éléments incertains, mais aucun champ de robots.
- `parseLocalOcrText` ne construit pas de `RobotRecord`.
- Le classificateur d'écran peut identifier une catégorie Robot, mais cela ne signifie pas que les statistiques du robot sont extraites.
- **À FAIRE :** constituer un corpus anonymisé et annoté de captures robot (nom, niveau, puissance, rareté, bonus, compétences, langue), puis définir les règles de confiance et les tests avant d'ajouter un parseur. Ne pas inventer de statistiques à partir du texte libre.

## Lot 199 — langues OCR et identification visuelle robot

**AUDITÉ — MOTEURS PRÉSENTS, COUVERTURE UTILISATEUR INCOMPLÈTE**

- ML Kit route ZH, JA et KO vers leurs reconnaisseurs spécialisés ; le russe ajoute Tesseract hors ligne ; une passe améliorée est bornée à 2 400 pixels de côté.
- Le sélecteur d'application reste limité à FR/EN/DE/TR/RU/ZH ; JA/KO ne sont pas encore des langues d'interface sélectionnables.
- Le rapprochement de portrait robot exige un catalogue local vérifié, dimensions identiques, similarité minimale de 0,92 et marge de 0,07. Un portrait ne renseigne jamais niveau, rareté, modules ou compétences.
- **À FAIRE :** tester sur captures réelles anonymisées (écrans, zooms, luminosité, compression, langues), compléter les modèles/catalogues vérifiés et décider si la comparaison RGB brute résiste suffisamment aux variations d'interface. Conserver l'état incertain en cas de doute.

## État de clôture

- Lots 195–199 : audit documenté, aucune modification fonctionnelle.
- Tests/build/Actions/APK : **NON EXÉCUTÉS**.
- Supabase : **AUCUNE MIGRATION APPLIQUÉE**, aucune donnée distante modifiée.
- OCR robot : **BLOQUÉ** jusqu'à réception d'un corpus anonymisé et annoté.
- Les lots K et N restent réservés à la phase finale de validation et de production de l'APK.
