# Lots 200 à 204 — audit parallèle ciblé

Branche contrôlée : `android/rebuild-from-main`
HEAD contrôlé avant rapport : `5a6fd2f1e93ec2d67c67813ec32d7ea78104744d`
Périmètre : protection du transfert, durabilité de la boîte de partage, concurrence Alliance, workflow APK et parité fonctionnelle.
Aucun build, test, workflow Actions, APK ou changement Supabase n'a été exécuté.

## Lot 200 — ZIP : consommation mémoire de l'export/import
**ÉTAT : CODE PRÉSENT, RISQUE CONFIRMÉ, CORRECTION À FAIRE.**

Fichier : `android/app/src/main/java/com/landsofjail/assistant/data/PlayerProfileBackupArchive.kt`.

- L'export lit les images dans des `ByteArray`, les conserve dans `imageBytes`, construit ensuite une map `entries` de `ByteArray`, calcule les checksums puis construit le ZIP.
- L'import `readArchive()` retourne une collection d'entrées en mémoire ; chaque image est ensuite écrite depuis son `ByteArray`.
- Les limites (160 Mio archive, 32 Mio par image, 16 Mio profils, 1 Mio manifeste, 1000 images) et contrôles SHA-256 sont présents, mais ne suppriment pas les pics de mémoire.
- La déduplication d'images par empreinte réduit les doublons, mais les images uniques restent retenues simultanément.

**À FAIRE :** exporter en flux vers un ZIP temporaire avec calcul SHA-256 en streaming ; importer en deux phases (validation/manifest puis extraction temporaire contrôlée) sans map globale d'images. Préserver le verrou, les limites, la vérification des octets exacts, le rollback et la règle « aucune référence de profil publiée avant image durable ». Ajouter tests de gros volumes, entrée malveillante, interruption et espace disque insuffisant. Ne pas modifier sans tests ciblés.

## Lot 201 — boîte de réception des images partagées
**ÉTAT : RISQUE DE DURABILITÉ CONFIRMÉ, CORRECTION À CONCEVOIR.**

Fichier : `android/app/src/main/java/com/landsofjail/assistant/MainActivity.kt`.

- `handleShareIntent()` fusionne les URI entrantes, appelle `SharedPreferences.commit()`, mais ignore son résultat.
- La liste est publiée dans l'état Compose même si le commit retourne `false`.
- Cela garde le partage utilisable tant que le processus reste vivant, mais une fermeture/arrêt du processus avant copie dans la file d'analyse peut perdre la seule trace durable de ces URI.
- Le commentaire du code décrit le maintien en mémoire, mais ne garantit pas la reprise après redémarrage.
- Le callback de consommation supprime la boîte seulement après confirmation de l'app, ce qui est une protection utile à conserver.

**À FAIRE :** rendre explicite l'état « reçu en mémoire / persisté / transféré dans la file durable ». Ne jamais supprimer l'inbox avant que la file d'analyse soit commitée. En cas d'échec de commit, conserver l'état en mémoire mais empêcher la consommation destructive et afficher un état récupérable ; vérifier la durée de validité des URI grants. Ajouter tests commit=false, arrêt processus, redémarrage, URI multiples et commit de file échoué. Aucune suppression de données existantes.

## Lot 202 — réponses réseau Alliance périmées
**ÉTAT : RISQUE DE COURSE REPÉRÉ, VALIDATION NÉCESSAIRE.**

Fichier : `android/app/src/main/java/com/landsofjail/assistant/ui/AllianceScreenRestored.kt`.

- Le `LaunchedEffect(linkedAllianceId, cloudUserId)` vide les données et permissions au changement d'alliance/compte, ce qui est une bonne protection initiale.
- Plusieurs requêtes successives remplissent ensuite les états (rang, roster, messages, demandes, vérifications et notifications).
- Il faut vérifier que toutes les opérations réseau sont annulables et que les réponses tardives ne peuvent pas repeupler l'écran avec l'ancien compte ou l'ancienne alliance.
- Les actions manuelles lancées via `scope.launch` ne sont pas toutes liées à la clé d'identité du chargement.

**À FAIRE :** utiliser un identifiant de génération/clé de requête (userId + allianceId) vérifié avant chaque publication d'état, y compris les rafraîchissements déclenchés après une action. Ajouter tests déterministes A→B avec réponse A retardée, déconnexion pendant chargement, et changement de compte. Ne pas modifier les règles R4/R5 ni les données serveur dans ce lot.

## Lot 203 — workflow de compilation et publication APK
**ÉTAT : CONFIGURATION LISIBLE, NON EXÉCUTÉE.**

Fichier : `.github/workflows/android-apk.yml`.

- Déclenchement manuel uniquement et garde de branche sur `android/rebuild-from-main` : protège le quota et évite les builds accidentels.
- Java 17, Android SDK / build-tools 35, Gradle 8.11.1.
- Les secrets de signature sont obligatoires ; l'étape vérifie keystore, mot de passe et alias avant les tests.
- Les tests Release et lint sont exécutés avant `assembleRelease`.
- L'APK est contrôlé avec apksigner, zipalign, aapt et SHA-256.
- Le `versionCode` est calculé avec `4000 + GITHUB_RUN_NUMBER`, donc supérieur au code 1897 déjà installé, sous réserve que le package et le certificat restent identiques.
- Les rapports sont archivés avec `if-no-files-found: warn` ; cela peut laisser un workflow vert sans rapport de test si Gradle n'a rien produit. C'est à distinguer d'un succès de tests.
- Le nettoyage d'artefacts intervient après publication et conserve les trois dernières exécutions réussies ; ce comportement doit être revu avant la première release finale pour ne pas supprimer une preuve utile.

**À FAIRE :** comparer les logs précis des runs échoués aux étapes actuelles, ajouter une vérification stricte de présence des résultats de tests et confirmer package/certificat/versionCode à partir d'un APK final. Ne pas lancer le workflow pendant cette phase.

## Lot 204 — parité fonctionnelle ancienne application / branche cible
**ÉTAT : INVENTAIRE NON TERMINÉ.**

Le tableau de bord, les écrans Robots/Settings et Alliance sont présents dans l'arbre cible, mais leur présence ne prouve pas la parité avec l'ancien dépôt. Les écarts de fonctions demandées restent à comparer fichier par fichier et parcours par parcours.

**À FAIRE :** établir une matrice ancienne version → branche cible pour Dashboard, Heroes, Robots, ressources, SvS, Settings, Ideas, Codes, logout, icône saisonnière, traductions et aides contextuelles. Ne pas merger de branche historique entière ; porter uniquement les éléments compatibles avec le modèle multi-profils actuel.

## Décisions de sécurité conservées
- `main` non modifiée.
- Aucune migration ou donnée Supabase modifiée.
- Aucune donnée joueur, image, capture, compte, clé ou secret supprimé.
- Aucun test, build, GitHub Actions ou APK lancé.
- Les phases K et N restent réservées à la validation finale.

## Prochaine vague parallèle
1. Lot 205–209 : concevoir et tester la boîte de partage durable, vérifier les chemins de reprise et démarrer la correction de course Alliance sans toucher aux règles serveur.
2. Lot 210–214 : spécification technique du ZIP streaming et matrice de parité avec l'ancien dépôt.
3. Lot 215–219 : audit des migrations Alliance, départ/exclusion R5 et routines cloud, en lecture et sans application de migration.
