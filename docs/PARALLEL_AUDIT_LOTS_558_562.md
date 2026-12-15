# Lots 558 à 562 — session TUS, limites de reprise et verrou de stockage

Branche : `android/rebuild-from-main`
Base : `a25ed89d46ec5be9b820ed95295817ec27276718`

## Lot 558 — changement de compte pendant un envoi TUS

**CORRECTION INTÉGRÉE**

`uploadArchiveTus` relit maintenant l'identité de session avant la reprise, avant la création d'une URL, avant chaque PATCH, après le retour du PATCH, avant la réconciliation d'un offset et avant de retourner un transfert terminé. Le chemin de l'URL TUS expirée revalide aussi la session avant de remplacer le checkpoint.

Si l'utilisateur se déconnecte ou change de compte pendant l'envoi, l'opération s'arrête au lieu de continuer à valider localement des blocs sous l'ancienne session. Le checkpoint chiffré reste conservé pour permettre une reprise ultérieure avec le compte d'origine. Si le serveur a reçu un bloc juste avant le changement, la prochaine reprise relira son offset et le réconciliera sans sauter d'octets.

**À VALIDER :** simulation réseau contrôlée du changement de compte avant PATCH, pendant PATCH, pendant HEAD et lors d'une URL expirée. Aucun appel réseau réel effectué.

## Lot 559 — limites du dernier bloc TUS

**TESTS AJOUTÉS — NON EXÉCUTÉS**

Dans `TusUploadOffsetTest.kt`, deux cas supplémentaires couvrent :
- un dernier bloc partiel : offsets serveur inchangé, intermédiaire et exactement final ;
- le rejet d'un offset au-delà de la taille et d'une archive vide / longueur de bloc nulle.

Ces tests complètent les cas de débordement `Long.MAX_VALUE`, de saut au-delà du bloc courant et d'offset inférieur au client.

## Lot 560 — sérialisation des sauvegardes locales

**AUDITÉ — TESTS EXISTANTS, NON EXÉCUTÉS**

`BackupStorageCoordinator` utilise un `ReentrantLock` commun pour export/import, attribution de générations et invalidation des autosaves. La suite actuelle vérifie que les opérations exclusives sont sérialisées, qu'une génération ancienne devient obsolète et qu'aucune nouvelle génération ne peut être attribuée pendant qu'une restauration détient le verrou.

**À VALIDER :** tests instrumentés Android avec autosave réel, changement de profil et restauration concurrents, puis interruption du processus. Les tests JVM seuls ne prouvent pas la durabilité après arrêt brutal.

## Lot 561 — images incluses dans les archives ZIP

**AUDITÉ — COUVERTURE DE BASE PRÉSENTE**

Le ZIP transporte les images effectivement référencées par les analyses, avec empreinte SHA-256, déduplication et restauration des fichiers privés avant publication des URI. Un scénario round-trip multi-profils/image existe déjà dans `PlayerProfileBackupArchiveTest.kt`.

**NON GARANTI :** captures non traitées, inbox MediaProjection/partage, fichiers temporaires et images non référencées. Le transfert doit être précédé du traitement des captures et de la levée de tous les états en attente ; conserver le téléphone source.

**À VALIDER :** URI inaccessible, fichier image manquant/corrompu, espace disque épuisé et ouverture réelle des images sur tablette.

## Lot 562 — conservation du checkpoint après changement de compte

**AUDITÉ — COMPORTEMENT LOCAL ATTENDU, TEST INTÉGRATION À FAIRE**

Le checkpoint TUS contient l'identifiant du compte d'origine et est chiffré. La reprise refuse une session dont l'identifiant diffère ; l'échec ne supprime pas le checkpoint. La nouvelle vérification pendant l'envoi évite également de remplacer ce checkpoint après un changement de session au moment où une URL expire.

**À VALIDER :** appareil réel : déconnexion, connexion à un autre compte, constat du refus de reprise et de la conservation de l'état ; reconnexion au compte d'origine et reprise du même ZIP. Ne pas supprimer le fichier local pour « débloquer » le transfert.

## Bilan

- **FAIT :** contrôle de session ajouté à toutes les phases sensibles du transfert TUS.
- **TESTS ÉCRITS :** bornes du dernier bloc TUS.
- **AUDITÉ :** verrou de stockage, round-trip des images référencées, checkpoint lié au compte.
- **À FAIRE :** tests d'intégration TUS et tests Android multi-comptes / concurrence.
- **NON EXÉCUTÉ :** aucun test, lint, build, GitHub Actions ou APK.
- Aucune donnée joueur, capture réelle, archive cloud, clé, secret ou migration Supabase distante modifiée.
- Téléphone source à conserver ; ne pas désinstaller l'application ni effacer ses données.
- `main` intact ; lots K/N et quota Actions réservés à la validation finale.
