# Lots 503 à 507 — vérification du transfert et protection des données

Branche : `android/rebuild-from-main`
Base : `3e636e7cc461aa3c279ce303c0b89839f90c9d61`

## Lot 503 — ne pas confondre envoi et vérification cloud

**CORRIGÉ**
- Le bouton d'export ZIP traitait un échec temporaire de lecture de l'historique cloud comme un succès complet et affichait « envoyé et vérifié ».
- Le résultat de l'envoi TUS et la lecture de l'historique sont maintenant distingués.
- Si l'historique répond, le message indique que l'archive a été retrouvée dans l'historique cloud.
- Si l'historique ne répond pas, l'envoi reste présenté comme terminé, mais l'interface avertit que la présence de l'archive n'a pas été revérifiée et demande d'actualiser avant le transfert tablette.
- Le comportement de conservation des données locales est inchangé.

Commit : `043180ba`.

## Lot 504 — reprise TUS et fenêtres d'interruption

**AUDITÉ**
- Le checkpoint est persisté avant le démarrage du TUS et contient compte, chemin privé, taille, SHA-256, objet, URL et offset.
- La reprise vérifie l'identité du compte, le chemin privé, la taille et le hash du ZIP.
- L'offset serveur est relu avant reprise ; les offsets après réponse ambiguë sont bornés au bloc actif (correction précédente).
- Un TUS expiré confirmé (404/410) crée un nouvel objet immuable ; une panne réseau ou une erreur serveur ne réinitialise pas arbitrairement l'envoi.
- Après finalisation/reprise, le checkpoint est effacé puis le fichier temporaire est supprimé. Une interruption entre ces opérations peut laisser un ZIP orphelin local, mais le nettoyage ciblé ne supprime que les fichiers générés correspondants lorsqu'aucun checkpoint n'est en attente.

**À FAIRE**
- Tests d'intégration/fault injection sur les interruptions après création TUS, PATCH partiel, dernier PATCH, finalisation distante, effacement du checkpoint et suppression du fichier.
- Vérifier sur service réel que la finalisation TUS est visible dans l'historique avant de déclarer le transfert validé sur appareil.

## Lot 505 — contenu de l'archive et captures

**CONFIRMÉ**
- Le ZIP exporte les profils, la progression Coach migrée, routines/minuteries et états SvS locaux.
- Les images sont exportées si elles sont référencées par les analyses du profil.
- La file OCR/inbox, les captures temporaires et les images non référencées ne sont pas garanties dans l'archive.

**PROCÉDURE AVANT TRANSFERT**
- Terminer ou examiner les captures en attente.
- Vérifier que les images importantes apparaissent bien dans les analyses du profil.
- Exporter le ZIP, puis restaurer sur tablette et ouvrir les images.
- Garder le téléphone source intact jusqu'à la validation complète.

## Lot 506 — restauration cloud historique

**AUDITÉ**
- Le champ de progression du payload cloud est nullable pour préserver la compatibilité des anciennes sauvegardes.
- Le composant de sélection transmet explicitement `ProgressionPlayerProfile?` au callback.
- Une absence de progression ne doit jamais être convertie en progression vide ni effacer silencieusement le Coach local.
- Le callback final de restauration doit être testé de bout en bout pour garantir la préservation de la progression locale lorsqu'un ancien payload n'en contient pas.

**À FAIRE**
- Test d'intégration : payload récent restaure progression du profil correspondant ; payload ancien nullable conserve les données Coach locales ; changement de compte bloque la restauration.

## Lot 507 — Alliance et données hors Alliance

**AUDITÉ**
- Les contrôles visibles utilisent le rang confirmé par le serveur.
- Les opérations de départ/exclusion ne sont pas encore couvertes par un parcours transactionnel complet.
- Un départ ou une exclusion ne doit pas supprimer le profil joueur, les captures, la progression, les sauvegardes ou le jeton FCM.
- Le dernier R5 doit avoir une succession validée avant toute opération de départ.

**À FAIRE**
- Définir les règles R4/R5, succession, demandes/invitations en attente et notifications, puis implémenter RPC transactionnels et tests de concurrence.

## Bilan

- **CORRIGÉ :** message de succès cloud désormais honnête lorsque l'historique ne peut pas être actualisé.
- **AUDITÉ :** checkpoint TUS, reprise, nettoyage des orphelins, contenu ZIP, restauration historique et protections Alliance.
- **À FAIRE :** tests fault-injection TUS, validation sur deux appareils, test restauration nullable et conception transactionnelle Alliance.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON TOUCHÉ :** profils, captures, ZIP source, données cloud, secrets, migrations distantes et configuration Supabase.
- `main` intact ; lots K et N réservés à la validation finale/APK.
