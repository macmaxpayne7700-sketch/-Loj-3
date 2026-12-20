# Lots 553 à 557 — reprise cloud, restauration multi-profils et stabilité

Branche : `android/rebuild-from-main`
Base : `99f45fbe9f4c2dfe9d26fa075bbb717c3b0fdc3e`
Commit test : `2d6a97e0b6a42a46fb4c493d7f31c1c6536865e9`

## Lot 553 — reprise TUS après interruption

**AUDITÉ — CODE PRÉSENT ; INTÉGRATION NON VALIDÉE**

Le checkpoint est chiffré AES-GCM et écrit durablement avant l'envoi. La reprise vérifie le compte propriétaire, le chemin privé canonique, la taille et le SHA-256 du ZIP. Elle recherche d'abord un objet déjà finalisé. Si une URL TUS est expirée (404/410), un nouvel objet immuable est créé ; les autres erreurs conservent l'état de reprise. Le serveur est interrogé pour son offset et les octets non confirmés ne sont pas sautés. Les blocs sont limités à 6 Mio et l'état est sauvegardé après confirmation.

**À VALIDER :** tests réseau/fault-injection sur arrêt brutal avant/après PATCH, finalisation distante, sauvegarde du checkpoint et suppression du fichier local. Aucun essai TUS réel exécuté ici.

## Lot 554 — changement de compte pendant le téléchargement cloud

**AUDITÉ — GARDE-FOUS PRÉSENTS ; TEST INTÉGRATION À FAIRE**

Le téléchargement contrôle le propriétaire, le chemin UUID/empreinte, la taille annoncée et réelle, puis calcule le SHA-256 en flux et synchronise le fichier. Après réception du corps, il relit la session : si le compte a changé ou disparu, le fichier temporaire est supprimé et n'est pas remis au parcours de restauration.

Le prédicat d'identité possède déjà des tests unitaires (même compte, autre compte, session absente et identité initiale vide).

**À VALIDER :** test HTTP déterministe où la session change pendant le flux, vérification de suppression du fichier partiel et test appareil avec déconnexion/changement de compte.

## Lot 555 — restauration Coach pour plusieurs profils

**TEST AJOUTÉ — NON EXÉCUTÉ**

Dans `PlayerProfileBackupArchiveTest.kt`, le nouveau test `zipRestoreKeepsCoachProgressionForEveryProfileAndRestoresActiveProfile` prépare deux profils avec des progressions Coach distinctes, exporte le ZIP, efface les données locales de test, puis importe l'archive.

Il vérifie le retour des deux profils, de leur progression respective, des marqueurs de migration et du profil actif d'origine. Le test complète les scénarios déjà présents pour migration Coach historique et restauration ZIP.

**À VALIDER :** exécution JVM puis transfert physique sur téléphone/tablette ; vérifier également les anciens profils dont la progression Coach est absente ou stockée dans l'ancien DataStore.

## Lot 556 — images de captures et limites de l'archive ZIP

**AUDITÉ — CODE ET TESTS DE BASE PRÉSENTS**

L'export n'inclut que les images référencées par les analyses des profils. Elles sont copiées par flux, dédupliquées par empreinte et ajoutées au manifeste SHA-256. L'import vérifie les entrées et les empreintes, restaure les fichiers privés avant de publier les références. Un test de round-trip existant couvre plusieurs profils et une image référencée.

**LIMITE IMPORTANTE :** les captures en attente, fichiers temporaires et images non référencées ne sont pas garantis dans le ZIP. Les files OCR/inbox doivent être traitées avant transfert ; le garde-fou refuse l'export/restauration lorsque l'état des captures n'est pas résolu.

**À VALIDER :** URI SAF révoquée, image manquante/corrompue, espace disque insuffisant, interruption pendant staging/rename et ouverture réelle de chaque image sur la tablette.

## Lot 557 — changement de profil, autosave et restauration concurrente

**AUDITÉ — VERROUILLAGE PRÉSENT ; STRESS APPAREIL À FAIRE**

Les opérations de sauvegarde/restauration utilisent le verrou exclusif commun. L'import invalide les générations d'autosave avant l'opération, exécute le garde-fou de capture sous verrou juste avant lecture, puis invalide à nouveau les générations en sortie. Les écritures tardives d'un ancien profil ne doivent donc pas écraser le snapshot restauré.

**À VALIDER :** test instrumenté avec autosave, changement de profil, arrivée d'une capture et import lancés dans des ordres concurrents ; arrêt du processus à chaque phase critique.

## Bilan de la série

- **FAIT :** un test écrit pour vérifier la restauration des progressions Coach de deux profils et du profil actif.
- **AUDITÉ :** reprise TUS, contrôle de session après téléchargement, transfert des images référencées, verrouillage des opérations de stockage.
- **À FAIRE :** tests d'intégration réseau TUS, changement de compte pendant téléchargement, stress Android et transfert réel téléphone → tablette.
- **NON EXÉCUTÉ :** aucun test, lint, build, GitHub Actions ou APK.
- Aucune donnée joueur, capture réelle, archive cloud, clé, secret ou migration Supabase distante modifiée.
- Le téléphone source doit rester intact jusqu'à validation complète ; ne pas désinstaller l'application ni effacer ses données.
- `main` intact ; quota Actions et lots K/N réservés à la validation finale.
