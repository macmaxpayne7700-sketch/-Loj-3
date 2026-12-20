# Lots 270 à 274 — verrouillage des priorités P0 avant transfert réel

Branche : `android/rebuild-from-main`
HEAD de départ : `e7779f5293e4c4b192b459a609eebef772a9eca1`
Ce lot consolide les constats précédents en critères d'acceptation. Aucun test/build/Actions/APK exécuté.

## Lot 270 — ZIP complet : critères bloquants
**ÉTAT : PROTECTIONS PRÉSENTES, MÉMOIRE ET TESTS BLOQUANTS.**

Avant de considérer le ZIP comme prêt :
- remplacer les maps d'images en ByteArray par une lecture/écriture streaming ;
- garder les limites physiques, central directory, SHA-256, chemins, déduplication et manifeste ;
- garantir image durable avant commit des profils ;
- conserver le rollback et les images si le rollback échoue ;
- tester archive tronquée, espace disque insuffisant, panne pendant extraction et commit.

## Lot 271 — partage/captures : critères bloquants
**ÉTAT : FILE DURABLE PRÉSENTE, ÉCHEC DU COMMIT INBOX NON COUVERT.**

- Contrôler le booléen de commit de l'inbox de partage.
- Ne pas consommer l'inbox avant commit de la file d'analyse.
- Conserver les captures et sources si une étape échoue.
- Tester arrêt forcé entre réception, inbox, file d'analyse et traitement.
- Tester les URI dont le grant de lecture est temporaire ou non persistable.

## Lot 272 — cloud et multi-profils : critères bloquants
**ÉTAT : DEUX PARCOURS CLOUD PRÉSENTS, PARITÉ ET ROUTINES PAR PROFIL À CLARIFIER.**

- Sync JSON : profils + progression, limites de payload et contrôle de propriétaire.
- ZIP cloud : archive complète, routines/images incluses, reprise TUS et hash.
- Décider si les routines sont communes ou par profil ; ne pas migrer tant que cette décision n'est pas prise.
- Vérifier les profils multiples, le profil actif, l'attribution de propriétaire et les conflits local/cloud.
- Vérifier qu'un échec de restauration n'efface jamais les données existantes de la tablette ou du téléphone source.

## Lot 273 — Android et CI : critères bloquants
**ÉTAT : CONFIGURATION ÉCRITE, NON VALIDÉE.**

- Exécuter tests unitaires Release et lint avec rapports non vides.
- Ajouter/exécuter les tests instrumentés Android.
- Tester Android 14, 15 et 16, Usage Access, FGS, MediaProjection, notification refusée, arrêt forcé et redémarrage.
- Vérifier applicationId, certificat exact, versionCode supérieur à 1897 et APK Release signé.
- Ne pas désinstaller l'application tablette pour contourner une incompatibilité.

## Lot 274 — preuve de transfert téléphone → tablette
**ÉTAT : AUCUNE VALIDATION APPAREIL DÉCLARÉE.**

La validation finale doit produire un inventaire comparatif avant/après :
- nombre et noms des profils ;
- profil actif ;
- héros et compétences ;
- robots et incertitudes ;
- ressources, puissance, Forticlad ;
- progression Coach, objectifs et SvS ;
- Alliance locale et identifiant cloud non secret ;
- routines/minuteries ;
- analyses, images et captures ;
- journaux d'événements et Gorilla.

Le téléphone reste la source de référence jusqu'à ce que toutes les catégories soient vérifiées sur tablette, après redémarrage. Une sauvegarde de la tablette avant remplacement est obligatoire.

## Ordre de déblocage P0
1. Corriger la durabilité de l'inbox de partage.
2. Implémenter le ZIP streaming et les tests associés.
3. Vérifier la reprise cloud et le modèle routines/multi-profils.
4. Ajouter les tests instrumentés et la matrice appareil.
5. Exécuter le transfert réel et comparer les données.
6. Seulement ensuite ouvrir la phase K/N et produire l'APK final.

Aucun effacement, désinstallation, changement de secret, migration distante ou donnée joueur modifiée. `main` intacte.
