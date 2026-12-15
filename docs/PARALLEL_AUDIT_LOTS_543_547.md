# Lots 543 à 547 — contrôles cloud, captures et transfert

Branche : `android/rebuild-from-main`
Base auditée : `c3352a921ec68c1ca2e1f835fd7f598e4c36c0cb`
Commit de tests : `1f88cc51397bfd624c9b2fa56a2ba4eb6dcfa639`

## Lot 543 — plafonds de collections de progression cloud

**TESTS AJOUTÉS — NON EXÉCUTÉS**

Dans `CloudProfilePayloadValidatorTest.kt`, trois cas vérifient le rejet de payloads dépassant les limites déjà appliquées par le validateur :
- 501 objectifs (maximum 500) ;
- 1 001 niveaux (maximum 1 000) ;
- 501 stocks de ressources (maximum 500).

Ces tests protègent le décodage/traitement des données cloud contre des collections démesurées. Ils ne prouvent pas à eux seuls le comportement réseau ni la restauration sur appareil.

## Lot 544 — identité de compte pendant une sauvegarde multi-profils

**AUDITÉ — CODE ET TESTS EXISTANTS**

La sauvegarde multi-profils capture l'identifiant du compte au démarrage, le transmet aux opérations de synchronisation de chaque profil et à la relecture finale. Le dépôt contient également `CloudProfileBatchIdentity` et ses tests : même compte accepté malgré le renouvellement du jeton, changement de compte rejeté, identité initiale vide rejetée.

**À VALIDER :** tests réseau/instrumentés avec changement de session entre deux profils et pendant la relecture finale. Aucune session réelle n'a été manipulée.

## Lot 545 — intégrité de l'inbox des captures

**AUDITÉ — CODE ET TESTS EXISTANTS**

`CaptureInboxValueParser` n'accepte que des URI `file:` absolues avec chemin non vide. Pour une liste partiellement corrompue, il conserve les entrées valides, déduplique et signale la corruption au lieu de déclarer l'inbox saine. Les tests existants couvrent URI historique, JSON partiellement invalide, doublons, mauvais types et URI non admises.

**À VALIDER :** redémarrage forcé, panne d'écriture du journal de quarantaine, permission/fichier devenu inaccessible et concurrence avec export ZIP sur appareil.

## Lot 546 — frontière entre sauvegarde cloud et archive ZIP

**AUDITÉ — CODE ET UI EXISTANTS**

La sauvegarde de profils cloud transporte les profils et la progression Coach, mais pas les images de captures ni les routines/minuteries locales. L'interface l'indique et oriente vers l'export ZIP pour ces données. Le ZIP reste donc le chemin de transfert local complet à contrôler ; le cloud seul ne doit pas être présenté comme une copie intégrale de l'appareil.

**NON VALIDÉ :** aucun cycle réel téléphone → archive → tablette n'a été effectué. Garder le téléphone source intact et ne pas désinstaller l'application.

## Lot 547 — dépendances encore bloquantes : Robot et Alliance

**BLOQUÉ / À VALIDER**

- Robot : la fusion et la saisie manuelle restent la voie sûre ; l'extraction OCR complète des bonus/compétences n'est pas à inventer sans corpus de captures anonymisées et annotées.
- Alliance : les gardes d'identité côté client sont présents, mais les scénarios retard réseau, RLS réel et opérations de départ/exclusion avec succession R5 doivent encore être validés/conçus. Aucune migration Supabase distante n'a été appliquée.

## Bilan de la série

- **FAIT :** trois tests supplémentaires écrits pour les plafonds de progression cloud.
- **AUDITÉ :** identité de compte multi-profils, parseur d'inbox, distinction cloud/ZIP.
- **À FAIRE :** tests d'intégration et d'appareil, validation réelle du transfert téléphone → tablette, corpus Robot anonymisé, règles/RPC Alliance.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- Aucune donnée joueur, capture, archive cloud, clé, secret ou migration Supabase distante modifiée.
- `main` reste intact ; quota Actions et lots K/N réservés à la validation finale.
