# Lots 468 à 472 — transfert cloud, progression, ressources et Alliance

Branche : `android/rebuild-from-main`
Base : `769785a2dfe7b552f0812506d80cae35bc29c181`

## Lot 468 — identité du compte après téléchargement d'une archive cloud

**CORRIGÉ**
- Le téléchargement vérifiait déjà l'appartenance du chemin au compte initial, le format UUID/empreinte, la taille annoncée, la limite physique et le SHA-256.
- Il revérifie maintenant l'identité de session après réception complète et vérification de l'archive.
- Si la session a disparu ou changé pendant le transfert, le téléchargement échoue ; le bloc de gestion d'erreur supprime le fichier destination partiel ou complet.
- Helper pur ajouté : `isCloudArchiveSessionCurrent`.

Commits :
- Code : `a476ab6ead7552723487ef02b92c4d0540d8fb2f`
- Test : `73cc2a8bba2a388cdf64e0c703f0837571dd7ace`

**TESTS ÉCRITS NON EXÉCUTÉS :** même compte, compte différent, session absente et identité initiale vide.

Limite restante : un essai instrumenté doit encore provoquer un sign-out/changement de compte pendant le flux HTTP réel et vérifier la suppression du fichier sur appareil.

## Lot 469 — moteur de progression et inventaire confirmé

**AUDITÉ — PROTECTIONS PRÉSENTES**
- Les identifiants d'étapes sont uniques et les prérequis manquants ne sont pas considérés comme satisfaits.
- Les dépendances cycliques sont distinguées des étapes seulement bloquées en aval.
- Les stocks OCR incertains ne remplacent pas un stock confirmé ; des observations confirmées contradictoires au même horodatage restent inconnues.
- Les coûts `NEEDS_CONFIRMATION` sont exclus des totaux connus ; les coûts et durées utilisent une addition saturante pour éviter le débordement.
- Les étapes incomplètes, bloquées ou cycliques sont signalées comme inconnues ; la durée totale reste absente si les données ou dépendances ne sont pas complètes.

**À FAIRE**
- Validation du catalogue bâtiment/laboratoire/héros/robots avec sources et versions du jeu.
- Tests métier multi-profils et comparaison à des comptes de ressources réels anonymisés. Aucun chiffre estimé ne doit être présenté comme vérifié.

## Lot 470 — routines et données de ressources

**AUDITÉ — PROTECTIONS PRÉSENTES**
- Le chargement des routines distingue un échec de lecture d'une liste réellement vide ; en cas d'échec, l'autosauvegarde est bloquée.
- L'écriture prend le verrou commun, vérifie la génération la plus récente et exige un `commit()` réussi.
- Les routines restent dans les données locales et l'archive ZIP ; elles ne sont pas déclarées synchronisées par le cloud léger des profils.
- Les objectifs SvS (puissance, troupes, ressources) et la préparation sont des champs séparés du profil ; l'interface ressources les expose.

**À FAIRE**
- Test appareil : restauration ZIP pendant que l'écran Ressources est ouvert, puis vérification des routines et objectifs après redémarrage.
- Vérifier l'exhaustivité du catalogue et la provenance des coûts ; l'audit ne certifie pas les valeurs de jeu non sourcées.
- Le journal d'événements conserve une date saisie libre ; validation/calendrier de date reste à améliorer.

## Lot 471 — isolation de l'Alliance

**AUDITÉ — PROTECTIONS PRÉSENTES**
- Le changement de compte ou d'alliance réinitialise d'abord les données cloud et les permissions affichées.
- Les chargements asynchrones sont annulés avec la composition et vérifient l'activité du contexte coroutine avant de publier leur résultat.
- Les actions manuelles relisent l'identité courante après suspension avant de mettre à jour l'écran.
- Les permissions UI reposent sur le rang cloud et non uniquement sur le rang local du profil.

**À FAIRE**
- Tests d'intégration RLS et tests retardés sur appareil pour changement d'alliance/compte pendant chaque action.
- Les opérations cloud de départ/exclusion et succession R5 restent absentes et nécessitent une RPC transactionnelle et une décision produit avant implémentation.
- Ne pas supprimer les données locales, captures, profils ou jetons FCM lors d'une future sortie d'alliance.

## Lot 472 — fonctionnalités restantes et décision de périmètre

**À FAIRE — NON DÉCLARÉ TERMINÉ**
- Sélecteur complet IT/JA/KO dans l'interface et traduction intégrée.
- OCR robot des statistiques détaillées : corpus de captures anonymisées et annotées nécessaire avant développement fiable.
- Comparaison visuelle complète avec l'ancien dépôt : icônes de ressources/saison, tableau de bord, réglages, idées, codes, déconnexion, édition manuelle des héros et présentation Robot.
- Bouton d'information contextualisé sur les fonctionnalités et conseils/objectifs automatiques du Coach.
- Compléter et sourcer le catalogue de progression ; les lignes non confirmées doivent rester explicitement estimatives/inconnues.
- Continuer le suivi dans l'issue #5 ; ne pas créer un second registre.

## Bilan

- **FAIT :** contrôle de session post-téléchargement et tests unitaires associés écrits.
- **AUDITÉ NON MODIFIÉ :** calcul progression, autosauvegarde routines, isolement des chargements/actions Alliance.
- **ÉCRIT NON EXÉCUTÉ :** tests `CloudArchiveSessionIdentityTest`.
- **À FAIRE :** tests réseau/appareil, corpus OCR Robot, fonctionnalités d'interface et données de progression manquantes.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON TOUCHÉ :** profils, captures, sauvegardes cloud, données Supabase, migrations et secrets.
- `main` intact ; lots K et N réservés à la validation finale et à la génération de l'APK.
