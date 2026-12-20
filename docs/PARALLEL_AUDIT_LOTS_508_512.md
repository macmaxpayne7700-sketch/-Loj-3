# Lots 508 à 512 — vérification exacte des sauvegardes cloud

Branche : `android/rebuild-from-main`
Base : `96685bb3ab5cc0b9a9a02952b6300083046bf0fa`

## Lot 508 — preuve de présence de l'archive envoyée

**CORRIGÉ**
- Le lot 503 distinguait déjà l'échec de lecture de l'historique, mais un second défaut subsistait : une réponse HTTP réussie de la liste suffisait à afficher « retrouvée », même si la liste ne contenait pas l'objet tout juste envoyé.
- Le bouton compare maintenant le chemin immuable et le SHA-256 de l'objet renvoyé par TUS avec les entrées réellement listées.
- Si l'objet exact n'est pas visible, l'interface ne prétend plus que sa présence a été vérifiée et demande de réactualiser avant le transfert tablette.
- Le résultat de l'envoi TUS n'est pas annulé par une absence temporaire dans la liste ; la situation est simplement présentée comme non vérifiée.

Commit : `5e564244`.

## Lot 509 — restauration d'un ancien profil cloud

**AUDITÉ**
- Le payload cloud autorise explicitement une progression Coach nullable pour les anciens formats.
- À la restauration, la progression est écrite uniquement lorsqu'elle est présente et que son `profileId` correspond au profil restauré.
- Si elle est absente, l'éditeur SharedPreferences ne touche ni la valeur `progression_profile_<id>` ni son marqueur de migration : la progression locale existante est donc préservée.
- Les URI d'images cloud ne sont jamais réutilisées ; seules les URI locales d'analyses portant le même identifiant sont réattachées.
- La restauration valide le propriétaire du cloud sous le verrou de session, puis écrit profil et registre de propriété dans le même commit de préférences.

**À FAIRE**
- Test instrumenté avec profil existant et progression locale, payload ancien sans progression, puis contrôle après redémarrage.
- Test avec identifiant d'analyse identique/différent pour confirmer le réattachement local des images.

## Lot 510 — pagination de l'historique cloud

**AUDITÉ**
- La liste est limitée au préfixe du compte connecté et lue par pages de 100.
- Les chemins sont dédupliqués ; une répétition de page interrompt la lecture au lieu de renvoyer une liste potentiellement incohérente.
- L'offset est borné et la pagination s'arrête sur page vide ou absence de page suivante.
- Les archives listées sont reconnues par le format UUID + SHA-256 dans le nom ; les autres objets ne sont pas présentés comme sauvegardes valides.

**À FAIRE**
- Tests réseau simulés avec plus de 100 archives, page vide, page répétée, ordre modifié entre pages, métadonnées de taille absentes et changement de session pendant la pagination.

## Lot 511 — cohérence du transfert téléphone/tablette

**CONFIRMÉ**
- Le cloud profile snapshot ne contient pas les octets des captures ; le ZIP est la voie de transfert des images référencées.
- Une restauration cloud de profil ne remplace que le profil ciblé, conserve les autres profils locaux et vérifie le compte propriétaire.
- Une restauration ZIP reste l'opération qui transporte les images et données locales incluses dans l'archive.

**À FAIRE**
- Parcours réel sur deux appareils : export ZIP du téléphone, présence exacte dans l'historique cloud, téléchargement tablette, vérification hash, import, vérification profil/Coach/images/routines/SvS, redémarrage et comparaison.
- Ne pas désinstaller l'application ni effacer le téléphone source avant ce contrôle.

## Lot 512 — qualité et validation

**NON EXÉCUTÉ**
- Aucun test unitaire/instrumenté, lint, build, GitHub Actions ou APK n'a été lancé.
- La correction du lot 508 doit recevoir un test ciblé au prochain créneau de validation.
- Aucun compte, profil, capture, archive cloud, secret, migration distante ou configuration Supabase n'a été modifié.
- `main` reste intact ; K et N demeurent réservés à la validation finale et à l'APK.

## Bilan

- **CORRIGÉ :** confirmation de présence liée au chemin exact et au SHA-256 de l'archive envoyée.
- **AUDITÉ :** compatibilité des anciennes sauvegardes cloud, conservation de la progression locale, réattachement d'images locales et pagination de l'historique.
- **À FAIRE :** tests instrumentés et validation complète téléphone → cloud → tablette.
- **NON EXÉCUTÉ :** aucun test/build/Actions/APK.
