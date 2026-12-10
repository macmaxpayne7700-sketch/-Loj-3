# Audit Android — sauvegarde et restauration

Date : 2026-12-09  
Dépôt : macmaxpayne7700-sketch/-Loj-3  
Branche : audit/amelioraciones-android  
Périmètre : Android uniquement. Ne pas modifier main ni la partie web.

## Lot de cinq chantiers

### 1. Export local complet
Constat vérifié dans LandsOfJailApp.kt :
- SharedPreferences `lands_of_jail_account_v1` : alliance_workspace, analyses (plafond 50), heroes, resources, current_power, progression_goal, building_progress, robot_progress, vip_level, pending_background_analyses et cloud_alliance_id.
- SharedPreferences `offline_routine` : minutes_*, duration_*, enabled_*, end_* et paused_* pour les routines.
- Les données d'authentification résident dans `loj_secure_auth_v1` et doivent être exclues de l'archive.
- Les captures locales sont stockées dans `filesDir/background-captures`.

À implémenter : archive ZIP versionnée avec manifeste, snapshot cohérent des préférences, images présentes et empreintes de contrôle. Signaler les images absentes sans supprimer les analyses textuelles.

### 2. Import sûr sur un second appareil
À implémenter : ouverture via Storage Access Framework, validation complète avant écriture, sauvegarde locale de sécurité, restauration atomique ou rollback, et protection contre l'écrasement par une archive vide/incomplète. Les URI d'images doivent être remappées vers les fichiers privés du nouvel appareil.

### 3. Images et historique
Constat vérifié :
- enqueueUrisSequentially copie les URI sélectionnées dans `filesDir/background-captures`.
- ScreenshotAnalysisWorker conserve l'URI reçue dans ScreenshotAnalysis.imageUriString.
- L'historique normal est limité à 50 entrées ; les résultats en attente sont stockés séparément dans pending_background_analyses avec un plafond de 50.
- Les captures déjà locales peuvent être incluses dans l'archive. Les URI externes non accessibles au moment de l'export devront être signalées.

À implémenter : table de correspondance URI source -> chemin ZIP -> URI locale restaurée, déduplication des images et gestion des références manquantes.

### 4. Synchronisation cloud Supabase
Constat vérifié dans le code et le schéma :
- Android écrit dans `player_profiles` avec syncPlayerProfile ; cette méthode est un upload, pas une restauration du profil complet.
- `game_account_profiles` existe avec colonnes user_id, profile_id, profile_name, state (jsonb), updated_at et clé primaire (user_id, profile_id).
- Les politiques RLS SELECT/INSERT/UPDATE/DELETE de game_account_profiles limitent l'accès à auth.uid() = user_id.
- Le code Android actuel ne lit pas cette table pour restaurer le profil.

À implémenter : lecture/écriture du même format versionné que l'archive locale, sous le compte authentifié, sans inclure les jetons d'authentification ni les images binaires dans le JSON. Comparer les dates/versions et ne jamais remplacer silencieusement des données locales plus récentes.

### 5. Tableau de bord et validation Android
Constat vérifié : DashboardScreen actuel conserve l'ancien écran centré sur capture/détection et autorisations. La nouvelle présentation attendue n'est pas présente dans la branche auditée. Ne pas inventer le design : retrouver la spécification déjà validée avant de modifier l'écran.

Tests d'acceptation obligatoires :
- export depuis l'ancien téléphone sans altérer ses données ;
- transfert du ZIP par partage Android, sans PC ni câble USB ;
- import sur tablette avec profil, héros, ressources, puissance, progression, alliance, routines, analyses et images ;
- fermeture/réouverture de l'application sans perte ;
- refus d'un ZIP corrompu, incomplet ou vide ;
- restauration cloud testée séparément, sans écrasement silencieux ;
- compilation/test Android uniquement après les modifications et tests prêts.

## Contraintes de sécurité et de livraison
- Ne jamais inclure les préférences `loj_secure_auth_v1`, jetons ou mots de passe dans la sauvegarde.
- Ne pas supprimer ni réinitialiser les données de l'ancien téléphone.
- Conserver les limites de 50 analyses historiques et 50 analyses en attente.
- Ne pas lancer de build GitHub Actions pour un simple audit ; quota Actions à préserver.
- Ne jamais fusionner vers main dans ce chantier.
- Partie web en pause jusqu'à validation complète d'Android.

## État de ce commit
Audit et documentation uniquement. Aucune donnée utilisateur modifiée, aucune migration Supabase exécutée, aucun APK compilé.

## Mise à jour — lot d'implémentation (9 décembre 2026)

Commits ajoutés sur la même branche de travail :

- `78ed31f` : premier service d'archive ZIP versionnée.
- `c33c9e4`, `c11a2e6`, `dbc4f25`, `8ea050c`, `5b6d0ab` : références d'images manquantes, types de préférences, limites de taille, validation stricte du manifeste et nettoyage.
- `74a9b4f` : commandes Android « Exporter mes données » et « Importer une sauvegarde » via le sélecteur de documents Android, avec confirmation avant remplacement et rafraîchissement des états affichés.
- `0fe4c39` : format JSON cloud versionné, sans URI d'images locales.
- `eb6a6b3` : lecture et écriture de `game_account_profiles` sous la session authentifiée, avec contrôle RLS côté base.
- `b9ddc59` : commandes manuelles de sauvegarde cloud et de restauration cloud, avec confirmation explicite pour la restauration.

### Garanties implémentées dans le code

- Le ZIP inclut les préférences du compte et les préférences des routines.
- Les jetons et secrets de connexion ne sont pas inclus.
- Les images accessibles sont intégrées une seule fois par empreinte SHA-256 ; les URI sont réécrites vers les fichiers privés du nouvel appareil.
- Le manifeste contrôle les empreintes, la version, le nombre d'images et les entrées ZIP autorisées.
- Les archives sont limitées en taille et les chemins ZIP suspects sont rejetés.
- L'import cloud restaure les données structurées et les routines, mais pas les images binaires. L'export local ZIP reste le moyen de transfert complet.
- La restauration locale et cloud demande une confirmation avant de remplacer les données présentes sur l'appareil.

### Validation restante avant livraison

Le code vient d'être ajouté sur la branche de travail, mais il n'a pas encore été compilé ni exécuté sur appareil. Il reste à faire une revue Kotlin ligne par ligne, corriger toute erreur de compilation, puis préparer des tests sur données factices (archive valide, archive corrompue, images manquantes, restauration et rollback). Ne pas lancer de nouveau workflow GitHub Actions avant cette étape, afin de préserver le quota.


## Revue corrective et compatibilité cloud (9 décembre 2026)

- Corrigé une erreur de syntaxe Kotlin dans le traitement des URI d'images (commit `906c67d`).
- La restauration cloud conserve désormais les URI d'images locales qui correspondent aux mêmes identifiants d'analyses (commit `dbb5f0d`). Les images binaires restent locales.
- Inspection réelle du schéma Supabase `public.game_account_profiles` :
  - clé primaire composite : `(user_id, profile_id)`, compatible avec `on_conflict=user_id,profile_id` ;
  - colonnes confirmées : `user_id`, `profile_id`, `profile_name`, `state` JSONB, `updated_at` ;
  - RLS activé ; politiques SELECT, INSERT et UPDATE limitées à `auth.uid() = user_id` ;
  - privilèges REST présents pour le rôle `authenticated`.
- Une ancienne ligne de sauvegarde existe avec l'identifiant `profile-main` et un état non versionné. Les méthodes Android utilisent maintenant cet identifiant par défaut au lieu de créer un second profil `default`.
- Lors d'une nouvelle sauvegarde cloud, l'ancien état non versionné est conservé dans `legacy_cloud_state` avant mise à jour. Si la lecture de l'ancien état échoue, l'envoi est interrompu pour éviter de l'écraser.
- La restauration d'un ancien état cloud importe seulement les tableaux reconnus lorsque les préférences locales correspondantes sont vides ; elle préserve les autres préférences locales et garde l'ancien JSON complet dans `legacy_cloud_state`.

### Statut des vérifications

- Revue statique corrective effectuée sur les trois fichiers Android modifiés.
- Schéma, clé primaire, politiques RLS et privilèges Supabase vérifiés en lecture seule.
- Aucune migration SQL ni modification directe des données Supabase n'a été exécutée.
- Aucun APK ni workflow Actions relancé ; compilation et tests sur appareil restent à faire après la revue complète.


## Série suivante — validation des données et durcissement des archives

- Inventaire des appels `getSharedPreferences` dans l'application : les deux espaces de données applicatives sont bien `lands_of_jail_account_v1` et `offline_routine`. Les préférences d'authentification Supabase sont séparées et ne sont pas incluses dans l'archive.
- Vérification que les analyses en attente `pending_background_analyses` sont incluses et traitées comme les analyses historiques pour les références d'images.
- Durcissement de l'export : si le JSON des analyses est invalide, l'export échoue explicitement au lieu de laisser passer une URI locale `file://` qui pointerait vers l'ancien appareil.
- Durcissement de l'import : si les références d'images dans le JSON d'analyse sont malformées, l'import est refusé avant le remplacement des préférences. Une URI interne `lojbackup://` non résolue ne doit jamais être conservée dans le profil actif.
- Les limites de taille, le manifeste, les sommes SHA-256, le nombre d'images et la liste autorisée d'entrées ZIP restent contrôlés avant l'écriture des préférences.

### Limites restantes avant validation APK

- Pas de compilation Kotlin/Android exécutée depuis cette revue.
- Pas de tests unitaires ou instrumentés exécutés ; le module ne déclare actuellement aucune dépendance de test dédiée.
- Les scénarios réels à valider sur deux appareils restent : export depuis le téléphone source, transfert par partage de fichier, import sur tablette, comparaison des profils/héros/ressources/analyses/minuteurs, puis restauration cloud sans écrasement involontaire.
- Aucun APK ni workflow Actions lancé pendant cette série.


## Mise à jour — protection contre l'arrêt brutal et limites ZIP (9 décembre 2026)

- Ajout d'un journal persistant dans les préférences dédiées `account_backup_recovery_v1`. Avant tout remplacement des préférences du compte et des routines, les anciennes valeurs typées sont enregistrées avec `commit()`.
- Au démarrage de l'interface Android, le journal est vérifié avant le chargement des états Compose. Si un import a été interrompu, les deux ensembles de préférences sont restaurés à leur état antérieur ; le journal n'est supprimé qu'après restauration réussie.
- En cas d'échec de restauration, le journal est conservé et un message d'erreur est présenté. La récupération est réexécutée au lancement suivant.
- L'import ZIP refuse désormais plus de 1 000 images, comme l'export, et une image dépassant 32 Mio déclenche une erreur dédiée au lieu d'être traitée comme une image manquante.
- Vérification de l'arborescence Git au commit de cette mise à jour : aucun dossier `android/app/src/test` ni `android/app/src/androidTest` n'existe actuellement. Le module Gradle ne déclare pas de dépendance de test dédiée.
- Ces contrôles sont une revue statique du code et de l'arborescence Git ; ils ne constituent pas une compilation ni un test réel sur appareil. Aucun workflow Actions ni APK n'a été lancé.


## Mise à jour — protections pendant une récupération en échec (9 décembre 2026)

- Si le journal de récupération ne peut pas être appliqué, les analyses d'arrière-plan en attente ne sont plus consommées ni supprimées.
- La persistance automatique des routines est également suspendue tant que la récupération est en erreur ; les préférences de minuteurs ne sont donc pas réécrites par l'écran Ressources dans cet état.
- Revue statique des routines : les champs `minutes_*`, `duration_*`, `enabled_*`, `end_*` et `paused_*` sont tous chargés et réécrits. Les échéances sont des timestamps absolus ; une pause conserve le temps restant, une reprise recrée l'échéance à partir du temps restant. Une routine activée sans échéance reste volontairement en attente jusqu'à son démarrage.
- Durcissement de l'export : la taille cumulée des images est maintenant plafonnée pendant leur lecture, et pas seulement après leur chargement en mémoire. Cela évite d'accumuler une quantité excessive d'images avant de constater que l'archive dépasserait 160 Mio.
- Ces contrôles restent une revue de code GitHub. Aucun test automatisé, compilation Gradle, import réel ou test de minuteur sur appareil n'a été exécuté.


## Mise à jour — protection contre le remplacement cloud involontaire (9 décembre 2026)

- `syncGameAccountState` refuse maintenant par défaut de remplacer une sauvegarde existante. Le remplacement nécessite le paramètre explicite `allowOverwrite = true`.
- L'écran Android demande désormais une confirmation supplémentaire avant l'envoi cloud et avertit que la copie distante pourrait être plus récente ; en cas de doute, l'utilisateur doit d'abord restaurer la copie cloud sur l'appareil.
- La lecture cloud reste distincte de la synchronisation du roster d'alliance.
- Limite importante : ce garde-fou évite un remplacement silencieux, mais ne compare pas encore automatiquement la date de dernière modification locale et celle de la ligne cloud. Il ne résout pas non plus une modification distante concurrente entre la lecture préalable et l'écriture. Une vraie résolution de conflit nécessite un jeton de version / contrôle conditionnel côté serveur et une date locale de dernière modification fiable.
- Aucun test réseau Supabase, compilation ou test tablette n'a été exécuté pour ce changement.


## Mise à jour — blocage des opérations pendant une récupération incomplète (9 décembre 2026)

- Si le journal d'import interrompu ne peut pas être restauré au démarrage, l'application bloque maintenant les quatre opérations de sauvegarde/restauration : export ZIP, import ZIP, sauvegarde cloud et restauration cloud.
- Les points d'entrée sont protégés à la fois au lancement du sélecteur de fichier et au moment de confirmer les dialogues. L'export ZIP vérifie aussi la condition dans son callback de résultat.
- Les opérations normales sur le profil et les routines restent protégées par les gardes d'autosauvegarde déjà présentes. La file d'analyses en attente n'est pas consommée tant que la récupération est en erreur.
- Le message demande de réparer d'abord la récupération ; aucune préférence n'est effacée ou réécrite par une opération de sauvegarde pendant cet état.
- Infrastructure de tests : le module Android ne déclare pas de dépendance de test dédiée dans son build.gradle.kts, et les chemins standards src/test et src/androidTest n'existent pas dans la branche inspectée. Les vérifications de cette série restent donc des revues statiques, pas des tests exécutés.


## Mise à jour — conservation des clés locales exclues des archives (9 décembre 2026)

- L'export ignore volontairement les clés dont le nom contient `token`, `password`, `secret`, `session` ou `auth`.
- L'import remplaçait pourtant l'intégralité des deux fichiers SharedPreferences avec `clear()`. Cela aurait pu supprimer une clé locale de cette famille si elle était stockée dans l'un de ces deux fichiers.
- Avant remplacement, l'import retire toute clé de cette famille fournie dans l'archive et recopie les valeurs existantes depuis l'appareil cible. Les identifiants locaux ne sont donc ni importés depuis l'archive, ni supprimés par le remplacement.
- Cette conservation est appliquée au remplacement ZIP et cloud, car ils passent par la même transaction.
- Revue statique uniquement ; aucune compilation ni exécution Android n'a été faite.



## Mise à jour — cohérence des analyses en attente et intégrité des images (9 décembre 2026)

- Un verrou commun coordonne maintenant le worker d'analyse, la consommation de la file, les instantanés ZIP/cloud et les remplacements de préférences. L'export prend une copie cohérente des préférences au moment de la capture, sans maintenir le verrou pendant la lecture des fichiers image.
- Le worker vérifie le résultat de `commit()` lors de l'ajout des analyses en attente et demande une nouvelle tentative WorkManager si l'enregistrement échoue.
- La consommation des analyses en attente enregistre dans un seul `commit()` l'historique, les héros, les ressources, la puissance, le niveau VIP et la suppression de la file. En cas d'échec, la file reste disponible pour une nouvelle tentative.
- La fusion évite de réinsérer une analyse dont l'identifiant est déjà présent, notamment après une tentative d'enregistrement interrompue.
- Les imports ZIP et cloud maintiennent le même verrou pendant toute la lecture/validation et le remplacement des préférences. Une analyse qui termine pendant l'import attend la fin de l'opération puis ajoute son résultat au profil importé, au lieu d'être effacée par le remplacement.
- À l'import ZIP, les images doivent maintenant avoir un nom `images/<SHA-256>.jpg` et leur empreinte réelle doit correspondre au nom du fichier, en plus du contrôle de checksum du manifeste.
- Contrôles effectués par lecture du code GitHub après écriture : imports Kotlin, appels au verrou commun, paramètres des instantanés et bloc de validation d'image. Cela reste une revue statique ; aucune compilation Gradle, aucun test automatisé et aucun import sur téléphone/tablette n'ont été exécutés.
- Aucun workflow GitHub Actions n'a été lancé et aucun APK n'a été recompilé.


## Mise à jour — protection contre les écritures cloud concurrentes (9 décembre 2026)

- La sauvegarde cloud ne fait plus un upsert qui pourrait remplacer une ligne modifiée après sa lecture.
- Si aucune ligne n'existe, l'insertion utilise `resolution=ignore-duplicates` avec retour de la représentation : une première sauvegarde concurrente gagne, l'autre reçoit un résultat vide et doit recharger la copie distante.
- Si une ligne existe déjà et que l'utilisateur confirme le remplacement, l'application effectue un PATCH conditionnel filtré par `profile_id` et la valeur exacte de `updated_at` lue juste avant. Si un autre appareil a modifié la ligne entre-temps, aucune ligne ne correspond et l'application signale le conflit au lieu d'écraser la version concurrente.
- Le contrôle repose sur le `updated_at` existant ; aucune migration SQL ni modification de schéma Supabase n'a été exécutée.
- La lecture interne conserve désormais aussi les métadonnées `updated_at` et `profile_name` avec le JSON de sauvegarde. La méthode publique de restauration continue de retourner le JSON seul pour ne pas casser les appelants existants.
- La confirmation utilisateur reste requise pour remplacer une sauvegarde existante. Cette protection contre les courses réseau ne compare pas encore automatiquement la fraîcheur du profil local à celle du cloud avant l'affichage du dialogue.
- Revue statique du code après modification uniquement. Aucun appel de sauvegarde Supabase réel, compilation Kotlin, test automatisé, APK ou workflow Actions n'a été exécuté.


## Préparation des tests Android — 10 décembre 2026

- Ajout de JUnit 4.13.2 et Robolectric 4.14.1 au module Android, avec les ressources Android disponibles pour les tests unitaires locaux.
- Ajout de `AccountBackupArchiveTest.kt` avec huit scénarios :
  1. export ZIP puis import, vérification des données joueur et routines, et conservation d'un secret déjà présent sur l'appareil cible ;
  2. transfert des images des analyses historiques et en attente, avec déduplication et vérification des URI recréées sur l'appareil cible ;
  3. conservation des routines personnalisées, notamment durée, activation, échéance et temps restant en pause, ainsi que des types de préférences Android float et string-set ;
  4. rejet d'une archive qui référence une capture absente, même si le manifeste et les sommes SHA-256 sont cohérents, sans remplacer le profil local ;
  5. rejet d'un fichier qui n'est pas un ZIP, avec vérification que le profil local reste inchangé ;
  6. rejet d'un ZIP dont le contenu a été modifié sans recalculer la somme SHA-256 du manifeste, avant toute modification du profil local ;
  7. simulation d'un arrêt pendant l'import en plaçant un journal de récupération, puis vérification que le profil et les routines antérieurs sont restaurés et que le journal est clôturé ;
  8. refus d'exporter une analyse dont la capture est inaccessible, sans modifier le profil local.
- Ces tests sont écrits mais **pas encore exécutés**. Aucun build Gradle, aucune compilation Android, aucun workflow GitHub Actions et aucun APK n'ont été lancés.
- Correction de limite : l'export compte maintenant aussi les octets du manifeste dans le plafond de 160 Mio, comme le fait déjà le lecteur ZIP à l'import.
- La récupération du journal est maintenant synchronisée avec le même verrou que le worker d'analyses et les opérations d'import/export, afin d'éviter une course au redémarrage si WorkManager reprend une analyse en attente.
- Limite : le sixième scénario valide la récupération au redémarrage à partir d'un journal simulé. Il ne simule pas encore un échec matériel de `SharedPreferences.commit()` pendant la transaction. Un test dédié de panne d'écriture nécessitera d'isoler le mécanisme de persistance derrière une interface injectable.
- Prochaine vérification : revue de compilation statique des nouveaux tests et des dépendances, puis exécution locale des tests si un environnement Gradle Android approprié est disponible, avant tout workflow distant.

- Correction complémentaire de l'import ZIP : le chemin d'une image est maintenant ajouté à la liste de nettoyage avant l'écriture du fichier. Si une écriture échoue au milieu, le fichier partiel est également supprimé par le gestionnaire d'échec.

- Validation supplémentaire des références d'images à l'import ZIP : seules les URI internes `lojbackup://images/...` sont désormais acceptées. Une URI externe ou un ancien `file://` provenant d'un autre appareil fait refuser l'archive au lieu de laisser une capture invalide dans le profil.
- Message d'export amélioré : si une ou plusieurs captures sont inaccessibles, l'application affiche explicitement que le transfert des captures est incomplet. Une sauvegarde sans image manquante est annoncée comme complète.

- Import ZIP durci : toute référence `lojbackup://images/...` doit correspondre à un fichier réellement présent et vérifié dans l'archive. Une capture référencée mais absente entraîne maintenant le refus complet de l'import avant remplacement des préférences. Un test dédié vérifie que le profil local reste intact.

## Mise à jour — refus des exports avec captures inaccessibles (10 décembre 2026)

- L'export ZIP échoue désormais si une analyse référence une capture qui ne peut pas être ouverte. Il ne crée plus une sauvegarde apparemment réussie en effaçant silencieusement cette référence.
- Le message d'erreur précise que l'export est annulé pour éviter un transfert incomplet. Les données de l'ancien téléphone ne sont pas modifiées.
- Ajout d'un huitième test Robolectric : une URI de capture inaccessible doit faire échouer l'export et préserver le profil local.
- Les tests restent écrits mais non exécutés. Aucune compilation Gradle, aucun workflow GitHub Actions et aucun APK n'ont été lancés.
