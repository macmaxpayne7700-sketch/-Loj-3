# Lots 105–109 — identité cloud, restauration, robots et notifications

Branche auditée : `android/rebuild-from-main`. Audit statique des sources et tests existants. Aucun build, test, workflow Actions ou APK lancé.

## Lot 105 — identité du batch cloud
- **FAIT / CONFIRMÉ** : l'écran capture l'identifiant de session au démarrage du lot, construit `CloudProfileBatchIdentity`, transmet `expectedUserId` à chaque `syncGameAccountProfile`, puis à `fetchGameAccountProfiles`.
- **FAIT / GARDE-FOU** : chaque méthode rafraîchit la session et compare l'identité avant son appel REST. Un changement de compte bloque donc le profil suivant ; le lot n'envoie pas les données du compte A avec le jeton du compte B.
- **FAIT / TESTS PRÉSENTS, NON EXÉCUTÉS** : tests de même compte après renouvellement, de changement de compte et d'identité initiale absente.
- **À FAIRE** : rendre `expectedUserId` obligatoire dans les API de batch ou créer une API dédiée, afin qu'un futur appelant ne puisse pas oublier le garde-fou. Ajouter un test d'intégration de changement de compte entre deux envois.

## Lot 106 — restauration cloud et transfert ZIP
- **FAIT** : l'écran distingue la sauvegarde de profils cloud (sans images de captures ni routines partagées) de l'archive ZIP complète ; cette limite est expliquée avant l'envoi.
- **FAIT / GARDE-FOU** : restauration d'un profil cloud limitée au même identifiant local ; les autres profils restent conservés ; identifiant, nom, payload et profil Coach sont vérifiés avant application.
- **FAIT / GARDE-FOU** : restauration ZIP avec dialogue de confirmation explicite ; l'écran indique que profils, routines et progression de la tablette seront remplacés et que le téléphone ne sera pas touché. Le téléchargement est vérifié par SHA-256 avant lancement.
- **ÉCART DÉJÀ CONNU, CONFIRMÉ** : import ZIP met encore les entrées en mémoire dans une map de `ByteArray` après staging du ZIP ; export conserve `imageBytes` puis une deuxième map `entries`. Les plafonds réduisent le risque mais ne suppriment pas les pics mémoire sur appareil limité.
- **À FAIRE** : extraction/import et export ZIP réellement en flux vers un staging privé, hash/limites par flux, validation complète avant publication ; tests de pression mémoire et d'interruption.

## Lot 107 — édition manuelle des robots
- **FAIT** : écran Robots avec ajout, édition et suppression ; modèle séparant incertitude du robot et de chaque compétence ; fusion OCR protège les valeurs connues des observations entrantes.
- **RISQUE CONFIRMÉ** : à chaque enregistrement manuel, l'écran reconstruit le robot avec `incertain = false` et reconstruit les compétences sans conserver leurs indicateurs d'incertitude. Modifier uniquement le nom d'un robot OCR peut donc faire passer pour confirmés le niveau, la puissance, la rareté et les compétences non revus.
- **À FAIRE / PRIORITAIRE** : conserver l'incertitude des champs non explicitement revus ; proposer une confirmation claire des données après vérification ; tests d'édition partielle et de préservation de l'incertitude. Ne pas traiter la simple ouverture/enregistrement comme une validation de toutes les valeurs.

## Lot 108 — langues et cohérence des écrans
- **ÉCART CONFIRMÉ** : `AppLanguage` reste à six langues actives (FR/EN/DE/TR/RU/ZH). Les écrans Robots et la carte cloud ont des traductions à six branches ; la carte cloud transporte aussi des chaînes italiennes mais ne possède pas de branche IT effective.
- **À FAIRE** : inventaire exhaustif et ajout coordonné IT/JA/KO dans le sélecteur, stockage des préférences, écrans, ressources, conseils, notifications/FCM, OCR et prompts. ES reste hors périmètre. Ne pas exposer une langue avant couverture complète.

## Lot 109 — notifications Alliance
- **FAIT / CONFIRMÉ** : Edge Function n'extrait que l'identifiant, l'alliance et l'auteur du message ; le push envoyé contient seulement identifiant destinataire, identifiant message et écran cible, jamais titre ni corps.
- **FAIT / GARDE-FOU** : destinataire contrôlé comme membre actif avant l'envoi ; Android vérifie permission, compte actif, destinataire égal au compte et identifiant de message. Le contenu reste à récupérer dans l'inbox protégée par RLS.
- **RISQUE RÉSIDUEL** : le membre peut quitter l'alliance après le contrôle serveur et avant la livraison FCM ; le push générique peut alors arriver, mais ne révèle pas le contenu. Une vérification supplémentaire juste avant l'appel FCM réduit la fenêtre sans rendre l'envoi atomique.
- **BLOQUÉ / EXÉCUTION** : déploiement Edge Function et présence du secret Firebase ne sont pas confirmés dans cet audit.
- **À FAIRE** : test de retrait d'alliance pendant la fenêtre d'envoi, test de changement de compte côté appareil, vérification du déploiement et du secret dans le tableau de bord sans afficher ni copier les secrets.

## Bilan
- **FAIT / AUDITÉ** : lots 105–109 ; le batch cloud existant épingle déjà l'identité ; la restauration présente des confirmations et vérifications ; les notifications ne transportent pas de texte.
- **ÉCART PRIORITAIRE** : l'édition partielle d'un robot peut effacer son indicateur d'incertitude.
- **À FAIRE** : correction de l'édition robot, API de batch à identité obligatoire, ZIP streaming, couverture IT/JA/KO, tests de concurrence Alliance.
- **NON EXÉCUTÉS** : tests, build, Actions et APK.
- Aucun profil, archive, capture, compte, membre, secret, token ou donnée Supabase n'a été modifié/supprimé.


## Correctif du lot 107 — incertitude préservée pendant l'édition manuelle

- **FAIT / CODE MODIFIÉ** : l'édition manuelle passe désormais par `applyManualRobotEdit`. Les incertitudes du robot et des compétences existantes sont conservées lorsqu'on modifie partiellement un enregistrement.
- **FAIT / GARDE-FOU UI** : une case explicite « J’ai vérifié toutes les données » est nécessaire pour lever les alertes d'un enregistrement incertain. Pour un nouveau robot saisi manuellement, les données sont considérées comme saisies par l'utilisateur.
- **FAIT / TESTS AJOUTÉS, NON EXÉCUTÉS** : trois tests couvrent l'édition partielle, la confirmation explicite et la création manuelle.
- **NON VÉRIFIÉ PAR EXÉCUTION** : compilation Kotlin/Compose, exécution des tests et comportement sur appareil. Ils restent réservés au chantier de validation K.
- Commits du correctif : `98a2228a`, `309ffc91`, `efa30adb`, `abc69837`, `8d6a8387`, `4b42abc5`.
