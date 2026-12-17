# Groupe 6433–6472 — sécurité Android et frontière de partage des captures

Branche examinée : `android/rebuild-from-main`
Dépôt : `macmaxpayne7700-sketch/-Loj-3`

## Périmètre inspecté

- `android/app/src/main/AndroidManifest.xml`
- `android/app/build.gradle.kts`
- `android/gradle.properties`
- `android/app/src/main/java/com/landsofjail/assistant/MainActivity.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`
- `android/app/src/test/java/com/landsofjail/assistant/ui/CaptureAnalysisQueueStoreTest.kt`

## Contrôles rassurants

- `android:allowBackup="false"` : la sauvegarde Android automatique de l'application est désactivée.
- `ScreenCaptureConsentActivity`, `FcmMessagingService` et `GameForegroundMonitorService` sont déclarés `exported="false"`.
- L'activité principale est exportée avec un filtre restreint aux partages `image/*`; les alias exportés portent les filtres de lancement système.
- Aucun `ContentProvider`, service d'accessibilité ou récepteur personnalisé exporté n'apparaît dans le manifeste inspecté.
- Le build cible API 35, minSdk 26 ; aucune permission de stockage général ni de lecture de médias n'est déclarée. Le partage repose sur les URI accordées par l'application source.
- Le type de build release ne désactive pas la vérification TLS Android par une configuration de sécurité réseau permissive visible dans les fichiers inspectés. Aucun fichier `network_security_config` n'est référencé.

## Points de risque confirmés par le code

### 1. Boîte de réception des URI partagées sans borne de taille ni de nombre

Dans `MainActivity.handleShareIntent`, les URI issues de `EXTRA_STREAM` sont ajoutées à la liste déjà persistée, puis toute la liste est sérialisée en JSON dans SharedPreferences. `loadPendingSharedUris` reconstruit ensuite le tableau sans limite de longueur ou de nombre d'éléments.

À l'inverse, la file durable d'analyses de `LandsOfJailApp.kt` possède une limite explicite de 1 048 576 caractères et vérifie la taille des fichiers individuels à 32 Mio. Cette protection n'existe pas au niveau de la boîte de réception des URI externes.

Impact plausible : accumulation de références si des lots ne peuvent pas être copiés/consommés, croissance incontrôlée des préférences et coût mémoire/CPU au redémarrage lors du parsing JSON. Il s'agit d'une surface d'épuisement de ressources, pas d'une preuve d'exécution de code ou d'accès arbitraire aux fichiers.

### 2. Admission d'un lot externe sans plafond de quantité ni budget global

Le partage multiple accepte toutes les URI présentes dans `EXTRA_STREAM`. La phase `enqueueUrisSequentially` déduplique les URI mais parcourt ensuite tout le lot et copie chaque source avant de tenter de remplacer la file persistée. Chaque copie est plafonnée individuellement à 32 Mio, mais aucun plafond global de nombre d'éléments ou de volume cumulé n'est appliqué à ce lot.

Impact plausible : consommation disproportionnée d'espace disque et de temps de traitement lors d'un partage multiple volumineux. Le plafond par fichier ne borne pas le coût total du lot.

### 3. Contrat de reprise des permissions URI à documenter et tester

L'activité tente de prendre une permission persistante uniquement si l'expéditeur a positionné `FLAG_GRANT_PERSISTABLE_URI_PERMISSION`, et ignore proprement l'échec. La boîte de réception conserve néanmoins les URI pour reprise après redémarrage. Le parcours normal copie les sources dès que Compose consomme la liste, mais le cas d'un arrêt du processus avant cette copie dépend de la durée réelle du grant fourni par le fournisseur.

Ce point est une lacune de validation du cycle de vie, pas un défaut de permission démontré : il faut tester les fournisseurs qui accordent seulement un accès temporaire, avec arrêt forcé/recréation de processus et partage multiple.

## Décision

Aucun patch n'est appliqué dans ce groupe. Les limites doivent être conçues de manière cohérente avec l'UX de partage multiple et la file d'analyse : plafond d'URI, plafond global de volume, taille maximale du JSON d'inbox, rejet explicite du surplus sans perdre les URI déjà acceptées, et politique de reprise/grant documentée. Un simple `takePersistableUriPermission` systématique serait incorrect car tous les fournisseurs ne proposent pas de grant persistable.

## Tests à ajouter pour la campagne finale (non exécutés)

- Inbox au plafond exact et juste au-dessus : aucune préférence existante ne doit être tronquée ou écrasée.
- Partage multiple au-delà du nombre maximal : les éléments admis restent récupérables et le surplus est signalé.
- Lots de plusieurs fichiers dont le volume cumulé dépasse le budget malgré chaque fichier sous 32 Mio.
- URI `content://` avec grant temporaire : copie immédiate, puis arrêt/redémarrage avant copie.
- URI inaccessible, fournisseur qui échoue, URI dupliquées et MIME incohérent.
- Vérifier que les URI rejetées ne sont pas envoyées au backend et que les captures déjà mises en file restent intactes.

## Exécution

- Audit statique uniquement.
- Aucun test, lint, build, compilation, APK ou workflow GitHub Actions exécuté.
- Aucune écriture Supabase ou production.
- Aucun changement sur le dépôt GitHub 1.
