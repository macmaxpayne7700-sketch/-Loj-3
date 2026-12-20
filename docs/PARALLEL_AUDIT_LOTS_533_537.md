# Lots 533 à 537 — transfert, reprise TUS et stabilité Android

Branche : `android/rebuild-from-main`
Base : `5a3731cf2994df498f72918325d66a8e3c23cb52`

## Lot 533 — reprise TUS et offsets

**TESTS AJOUTÉS — NON EXÉCUTÉS**

Trois cas ajoutés à `TusUploadOffsetTest.kt` :
- dernier chunk se terminant exactement à `Long.MAX_VALUE`, sans débordement ;
- taille totale négative et offset courant supérieur à la taille totale ;
- offset serveur inférieur à l'offset courant.

La règle reste stricte : l'offset serveur doit être explicable par le seul chunk en cours. Les interruptions réseau, la reprise sur serveur et la finalisation TUS nécessitent encore des tests d'intégration/fault-injection.

## Lot 534 — révocation de Usage Access

**TESTS AJOUTÉS — NON EXÉCUTÉS**

Nouveau `UsageEventsQuerySafelyTest.kt`, quatre cas :
- une `SecurityException` de révocation devient un résultat indisponible ;
- une réponse normale est restituée sans transformation ;
- une erreur inattendue reste propagée ;
- une erreur fatale de liaison n'est pas absorbée.

Aucun test Android réel de révocation depuis les paramètres n'a été exécuté.

## Lot 535 — inbox de captures et quarantaine

**AUDITÉ — TESTS EXISTANTS**

Le parseur conserve les URI locales valides même si d'autres entrées sont corrompues, signale l'état corrompu et déduplique. La quarantaine conserve les valeurs invalides, limite la taille et le nombre d'entrées, et refuse de supprimer la source si le journal ne peut pas être écrit. Les tests existants couvrent notamment les écritures concurrentes et les limites de journal.

**À FAIRE :** tests appareil après arrêt forcé, redémarrage, manque d'espace et reprise d'une capture reçue pendant un export.

## Lot 536 — transfert téléphone → tablette

**AUDITÉ — DEUX VOIES À NE PAS CONFONDRE**

- La sauvegarde cloud des profils transporte les profils et la progression Coach, mais pas les images de captures, routines et minuteries locales.
- L'archive ZIP transporte les données locales prises en charge, y compris les images référencées par les analyses, routines et progression.
- Les inbox de captures en attente/quarantaine bloquent l'export ZIP afin d'éviter une archive incomplète.
- Le téléchargement cloud vérifie compte, chemin, taille et SHA-256 avant restauration.

**NON VALIDÉ :** transfert réel complet sur téléphone et tablette, vérification visuelle des images, profils multiples, changement de compte et conservation du téléphone source. Ne pas supprimer ni désinstaller l'application du téléphone avant cette validation.

## Lot 537 — clarté du parcours de sauvegarde

**AUDITÉ — AVERTISSEMENT DÉJÀ PRÉSENT**

L'écran cloud indique explicitement que les images, routines et minuteries ne sont pas incluses et renvoie vers l'export ZIP. Ne pas présenter une sauvegarde de profil cloud comme une copie complète de l'appareil.

## Bilan

- **FAIT :** sept tests écrits (3 TUS, 4 UsageStats), non exécutés.
- **AUDITÉ :** parseur/quarantaine de captures, séparation sauvegarde cloud profil et archive ZIP, limites du transfert.
- **À FAIRE :** essais physiques téléphone → cloud/ZIP → tablette et tests d'interruption/révocation.
- Aucun test, lint, build, GitHub Actions ou APK exécuté.
- Aucune donnée joueur, capture, archive cloud, secret ou migration Supabase distante modifiée.
- `main` intact ; K/N réservés à la validation finale et à l'APK.
