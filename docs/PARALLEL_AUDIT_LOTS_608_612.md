# Lots 608 à 612 — confirmation cloud avant suppression de la reprise TUS

Branche : `android/rebuild-from-main`

## Lot 608 — distinguer fin du flux TUS et présence de l'archive

**CORRIGÉ**

Le retour de `uploadArchiveTus()` indique que le serveur a atteint la fin du flux. Il ne suffit pas, à lui seul, à autoriser l'effacement du checkpoint local. Les deux chemins d'envoi et de reprise interrogent maintenant l'historique Storage avant de considérer l'archive comme acquise.

## Lot 609 — conserver le ZIP et le checkpoint si l'historique ne confirme pas

**CORRIGÉ**

Après un transfert TUS, si l'historique ne contient pas encore l'objet exact, l'opération échoue explicitement. Le checkpoint chiffré et le ZIP privé restent en place : une reprise ultérieure peut recontrôler l'objet ou poursuivre le transfert. Le checkpoint n'est effacé qu'après vérification positive.

## Lot 610 — identité exacte de l'objet

**CORRIGÉ**

La vérification porte sur le chemin immuable, le SHA-256 et la taille annoncée. Une entrée au même chemin et avec la même empreinte mais une taille différente ne suffit plus. Le chemin de reprise déjà finalisé utilise la même vérification avant de nettoyer son état local.

## Lot 611 — identité du compte autour de la vérification

**CORRIGÉ**

Le compte actif est contrôlé avant et après la lecture de l'historique. Une bascule de compte pendant la vérification empêche de valider l'archive sous la nouvelle session.

## Lot 612 — régression ciblée

**TEST ÉCRIT — NON EXÉCUTÉ**

Ajout d'un cas qui refuse la confirmation lorsque le chemin et le SHA-256 correspondent mais que la taille diffère. Les tests existants couvrent aussi le chemin différent, l'empreinte différente et l'historique vide.

## Limites restantes

**À FAIRE**

- Les tests Android n'ont pas été exécutés.
- La validation réelle sur téléphone et tablette reste nécessaire : coupure réseau après le dernier PATCH, arrêt forcé avant/après la publication Storage, reprise après reconnexion et changement de compte.
- Le transfert complet des données joueur n'est donc pas déclaré validé.

## Exécution et sécurité

- Aucun test, lint, build, GitHub Actions ou APK exécuté.
- Aucun ZIP joueur, capture, compte, secret ou donnée cloud modifié.
- Aucune migration Supabase distante appliquée.
- `main` intacte ; quota Actions et lots K/N réservés.
