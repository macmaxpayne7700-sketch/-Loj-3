# Lots 205 à 209 — reprise durable, sauvegarde cloud et couverture des tests

Branche : `android/rebuild-from-main`
HEAD de départ : `4bfbb995120e5044eab54d6cef0f65e140f4de07`
Aucun test/build/Actions/APK exécuté. Audit statique des fichiers et tests existants.

## Lot 205 — journal de quarantaine de la boîte de réception
**ÉTAT : PROTECTION PRÉSENTE ; TESTS ÉCRITS NON EXÉCUTÉS.**

Fichier : `capture/CaptureInboxQuarantine.kt`.
- Journal versionné, limité à 256 Kio et 512 entrées.
- La valeur corrompue est ajoutée au journal et la clé source supprimée/remplacée dans le même `SharedPreferences.commit()`.
- Si le journal est trop gros, mal formé ou saturé, l'opération refuse et conserve la source.
- Tests existants : plusieurs valeurs, migration ancien format, taille/compte dépassé, concurrence et expansion JSON.

**À VALIDER :** exécuter ces tests en phase autorisée, puis tester le stockage réel après arrêt brutal. Cette quarantaine protège les valeurs corrompues ; elle ne résout pas l'échec du commit de l'inbox saine lors d'un partage entrant (lot 206).

## Lot 206 — durabilité du partage entrant
**ÉTAT : RISQUE CONFIRMÉ ; TEST SPÉCIFIQUE ABSENT.**

Fichier : `MainActivity.kt`.
- Le partage entrant fusionne les URI et tente un commit sous `BackupStorageCoordinator.withExclusive`.
- Le résultat booléen de ce commit n'est pas utilisé ; les URI sont tout de même publiées dans l'état Compose.
- Les tests actuels `MainActivityStorageFailureTest` couvrent les erreurs fatales et les échecs ordinaires de permission URI, mais pas un commit SharedPreferences qui retourne false.
- Le callback de consommation retire l'inbox seulement après la confirmation de l'app que toutes les URI sont dans la file d'analyse ; cette règle doit rester.

**À FAIRE :** ajouter un état de persistance explicite et un test d'échec commit. En cas d'échec, ne pas annoncer que l'inbox est durable ; conserver l'état en mémoire et bloquer la suppression/consommation jusqu'à confirmation durable. Tester également le redémarrage et l'échec de commit de la file d'analyse. Ne pas supprimer les captures déjà finalisées.

## Lot 207 — distinguer les deux sauvegardes cloud
**ÉTAT : FONCTIONNALITÉS DISTINCTES CONFIRMÉES ; CLARIFICATION DU SUIVI.**

Fichiers : `CloudPlayerProfileBackupCard.kt`, `SupabaseAuthRepository.kt`.
- La synchronisation cloud des profils individuels utilise `game_account_profiles` et un état JSON limité à 750 000 octets ; l'écran précise que les images de captures et les routines/minuteries locales ne sont pas incluses dans cette synchronisation.
- Un second parcours, distinct, exporte `PlayerProfileBackupArchive.exportToCacheFile()`, envoie le ZIP complet vers le stockage privé via TUS, et conserve un état de reprise chiffré.
- L'écran annonce explicitement que ce ZIP complet contient profils, progression, routines et images. Le parcours liste les archives et permet leur restauration.
- Donc « routines et images absentes du cloud » est vrai pour la synchronisation JSON des profils, mais faux pour le parcours ZIP complet vers Storage.

**À FAIRE :** conserver cette distinction dans toute documentation et valider le parcours ZIP complet sur deux appareils. Vérifier également l'isolation du compte, la reprise TUS, le téléchargement et le SHA-256 avant adoption. Pas de modification serveur dans ce lot.

## Lot 208 — protection avant restauration cloud
**ÉTAT : GARDE-FOUS PRÉSENTS, VALIDATION RÉELLE MANQUANTE.**

- La carte demande une confirmation avant de remplacer les profils, routines et progression sur la tablette.
- Le téléchargement vérifie le SHA-256 avant d'appeler le parcours de restauration local.
- Si le démarrage de restauration est refusé, le fichier vérifié est supprimé ; si le téléchargement échoue, le fichier temporaire est supprimé.
- La restauration locale passe par l'archive ZIP commune et son verrou de stockage.

**À VALIDER :** échec réseau, mauvais hash, fichier incomplet, opération locale active, commit final impossible, reprise après redémarrage et coexistence de profils non concernés. Vérifier qu'un échec ne touche jamais les données du téléphone source.

## Lot 209 — couverture des tests du transfert
**ÉTAT : COUVERTURE PARTIELLE ; NON EXÉCUTÉE.**

Tests repérés :
- Quarantaine : plusieurs cas de journal et concurrence.
- MainActivity : erreurs fatales et permission URI facultative.
- Archive : tests dédiés de validation ZIP, limites, identités et restauration déjà présents dans l'arbre.
- Les tests ciblant le commit=false de l'inbox, la perte de processus entre réception et copie durable, et la reprise de bout en bout cloud téléphone→tablette ne sont pas identifiés dans les fichiers consultés.

**À FAIRE :** créer les tests déterministes manquants sans les exécuter avant la phase de validation. Puis planifier une matrice d'essai appareil source/appareil cible, avec comparaison des profils, héros, robots, ressources, progression, journaux, routines et images.

## Règles maintenues
- Aucun build, test ou workflow Actions déclenché.
- Aucune migration Supabase appliquée et aucune donnée distante modifiée.
- Aucune donnée joueur, archive ou capture supprimée.
- `main` intacte ; branche cible uniquement.
- K et N réservés à la validation finale.

## Prochaine vague
- 210–214 : spécification et refactor ZIP streaming, avec stratégie de reprise et tests de non-régression.
- 215–219 : génération de requête Alliance et tests de réponses réseau périmées, sans modifier les règles R4/R5.
- 220–224 : audit cloud/SQL des départs et exclusions Alliance, plus inventaire des routines et minuteries par profil.
