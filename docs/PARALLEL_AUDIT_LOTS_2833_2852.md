# Groupe 2833–2852 — robustesse des identifiants de ressources

Branche : `android/rebuild-from-main`

## Problème corrigé

La normalisation des ressources personnalisées pouvait produire un identifiant vide lorsqu'un libellé non vide ne contenait que de la ponctuation. La fusion des stocks pouvait alors échouer lors de la création de l'enregistrement normalisé.

Le repli conserve désormais le libellé d'origine (après trim et minuscules) si le nettoyage alphanumérique donne une chaîne vide. Un libellé réellement vide reste vide et n'est pas accepté artificiellement.

## Test ajouté

- Cas `!!!` : identifiant normalisé non vide.
- La fusion conserve l'enregistrement, sa quantité et son statut confirmé.
- Test ajouté mais non exécuté.

## Périmètre

Aucun changement des calculs de progression, des quantités, des objectifs ou des données existantes. Aucun profil, capture, compte, session ou donnée Supabase modifié. Aucun test/build/compilation/lint/Actions/APK lancé. `main` reste intacte.
