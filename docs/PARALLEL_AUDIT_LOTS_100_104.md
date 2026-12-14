# Lots 100–104 — OCR robots, langues, archives et identité de session

Branche : `android/rebuild-from-main`.
Audit statique du code courant. Aucun test, build, workflow Actions, APK ou déploiement lancé. Aucune donnée utilisateur, aucun secret et aucune donnée Supabase modifiés.

## Lot 100 — OCR local des robots
- **FAIT / CODE EXISTANT** : `RobotRecord` et `RobotSkill` contiennent nom, niveau, puissance, rareté, compétences et marqueurs d'incertitude. L'écran Robots permet l'ajout et la correction manuels. `mergeRobotRecords` protège les champs existants non incertains.
- **ÉCART CONFIRMÉ** : `LocalOcrExtraction` ne possède aucun champ robots ; `parseLocalOcrText` n'émet que puissance, ressources et héros. Le fallback OCR local ne construit donc aucun `RobotRecord`, malgré la reconnaissance visuelle serveur.
- **GARDE-FOU EXISTANT** : `RobotPortraitMatcher` ne reconnaît que des modèles de portrait fournis par un catalogue vérifié ; le portrait ne renseigne jamais niveau, rareté ou compétences.
- **À FAIRE** : constituer un corpus annoté de captures robot (écrans liste, détail, compétences, langues), puis extraire par zones/étiquettes avec confiance par champ. Les données ambiguës doivent devenir incertaines et passer par confirmation. Ne pas ajouter de regex globale sur les nombres ou niveaux.
- **NON MODIFIÉ** : aucun parseur robot heuristique ajouté sans corpus fiable.

## Lot 101 — langues de l'application
- **ÉCART CONFIRMÉ** : `AppLanguage` expose toujours FR, TR, RU, ZH, DE et EN uniquement. Les écrans Robots et les libellés de modes utilisent des `when` exhaustifs sur ces six valeurs.
- **ÉCART CONFIRMÉ** : l'extension IT/JA/KO n'est pas une simple entrée de liste : les labels des écrans, ressources, conseils, notifications, fallback FCM, prompts et préférences doivent être traités ensemble.
- **FAIT / OCR** : le moteur OCR sélectionne déjà les modèles ML Kit chinois, japonais et coréen par code de langue ; le russe possède un passage Tesseract facultatif. Cela ne rend pas les langues disponibles dans le sélecteur global.
- **À FAIRE** : inventorier toutes les chaînes et les `when` exhaustifs, définir les codes BCP-47/persistés, migrer les anciennes préférences sans perte et compléter les traductions avant d'exposer les trois langues. Espagnol reste exclu selon la décision du projet.
- **NON MODIFIÉ** : aucune entrée partielle IT/JA/KO ajoutée.

## Lot 102 — mémoire ZIP export/import
- **FAIT / GARDE-FOUS** : export vers fichier de staging privé, limite 160 Mio, 32 Mio par entrée, 1 Mio manifeste, 1 000 images, SHA-256 par entrée et vérification de l'archive écrite avant publication SAF. Import vérifie la liste exacte des entrées, les empreintes, le manifeste, les profils et les limites avant le remplacement des préférences.
- **ÉCART CONFIRMÉ** : l'export garde les images dans `imageBytes`, construit ensuite une seconde map `entries` de `ByteArray`, puis calcule les empreintes avant d'écrire le ZIP. L'import `readArchive` conserve également les entrées en mémoire avant validation et restauration.
- **À FAIRE** : remplacer ces maps par un parcours streaming vers un répertoire temporaire privé : taille/hash pendant extraction, validation complète du manifeste et de l'ensemble des entrées avant publication des profils, puis nettoyage limité aux fichiers temporaires créés par cet import. Pour l'export, écrire les images directement dans le ZIP de staging et enregistrer les empreintes au fil de l'écriture.
- **PRÉCAUTION** : conserver les mêmes contrôles de doublons, tailles, SHA-256, nombre d'images, références et atomicité ; ne jamais publier un profil avant validation complète.

## Lot 103 — changement de compte pendant la synchronisation
- **FAIT / GARDE-FOUS** : les méthodes de profil cloud rafraîchissent la session et peuvent comparer `expectedUserId` ; les sauvegardes ZIP en reprise vérifient que le compte connecté correspond au compte propriétaire de l'envoi TUS. La session locale est chiffrée AES/GCM et le sign-out attend la suppression durable des valeurs locales.
- **ÉCART / RISQUE À TESTER** : `syncGameAccountProfile` accepte `expectedUserId = null` par défaut. La vérification compare l'identité au moment du rafraîchissement, mais aucun verrou de session ne couvre le cycle réseau entier (le verrou documenté est explicitement réservé aux transactions locales courtes, sans réseau). Le changement de compte pendant un envoi ou une série de profils doit donc être testé avec un identifiant attendu obligatoire au niveau du batch.
- **À FAIRE** : tracer tous les appelants, imposer l'identité capturée au début du lot, vérifier à nouveau l'identité avant chaque envoi et avant de marquer le lot terminé ; en cas de changement, interrompre sans relier les données à l'autre compte et conserver les sauvegardes locales/reprises.
- **NON MODIFIÉ** : aucun verrou réseau global ajouté, afin de ne pas bloquer sign-in/sign-out ni créer de deadlock.

## Lot 104 — condition Ada et cohérence tactique
- **ÉCART CONFIRMÉ** : le serveur accepte la compétence Ada dès qu'un texte de nom/description contient des termes génériques (attaque, dégâts, offensif, défense ennemie), avec niveau simplement non vide. Ce n'est pas une identification fiable de la compétence de guerre spécifique.
- **FAIT / GARDE-FOU** : les ratios Cage autorisés sont filtrés côté serveur par rôle et liste fermée ; les ratios Tumulte ne sont pas structurés et les rôles garnison/renfort/tourelles sont séparés.
- **À FAIRE** : faire confirmer la compétence Ada canonique et son seuil de niveau avant d'autoriser 1/9/90. En attendant, supprimer l'exception automatique ou la traiter comme non confirmée dans les recommandations.
- **NON MODIFIÉ** : aucune règle tactique modifiée sans référence validée.

## Bilan
- **AUDITÉ NON MODIFIÉ** : lots 100–104.
- **FAIT / CODE EXISTANT** : modèle Robot et édition manuelle, garde-fous du matcher de portraits, reconnaissance ML Kit ZH/JA/KO et Tesseract RU, intégrité ZIP et reprise TUS par compte.
- **ÉCARTS CONFIRMÉS** : aucun robot issu du parseur OCR local ; six langues seulement ; export/import ZIP conservent de gros tableaux de bytes ; identité attendue facultative sur synchronisation unitaire ; condition Ada textuelle trop large.
- **À FAIRE** : corpus robot annoté, plan de traduction complet, ZIP streaming, tests de changement de compte, référence exacte de compétence Ada.
- **AUCUNE ACTION DESTRUCTIVE** : aucun profil, archive, capture, membre, compte, secret ou token supprimé/modifié.
