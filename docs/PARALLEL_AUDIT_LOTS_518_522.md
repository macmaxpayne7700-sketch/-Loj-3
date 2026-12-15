# Lots 518 à 522 — pagination cloud, surveillance Android et file de captures

Branche : `android/rebuild-from-main`
Base : `c80ec9e818a7c538126a3fb40cad9d461f9f0973`

## Lot 518 — pagination des archives cloud

**TESTS AJOUTÉS — NON EXÉCUTÉS**

Le calcul de pagination avance par le nombre brut de lignes retournées par Storage, y compris les objets qui ne sont pas retenus comme archives. La fonction utilise `Math.addExact`, donc un débordement ne peut pas faire revenir l'offset à une valeur négative ou dupliquée.

Tests ajoutés dans `CloudArchivePaginationTest.kt` :
- limite de page nulle rejetée ;
- débordement de l'offset rejeté par `ArithmeticException`.

Aucune modification de protocole ou de données cloud.

## Lot 519 — fenêtre UsageStats Android

**TESTS AJOUTÉS — NON EXÉCUTÉS**

Le calcul existant :
- refuse une fin de fenêtre non positive ;
- borne la première lecture à la fenêtre demandée ;
- conserve un chevauchement de deux secondes pour les lectures incrémentales ;
- revient à une fenêtre de base en cas de recul de l'horloge ;
- ramène une fenêtre nulle/négative à une milliseconde.

Nouveau fichier `UsageEventsQueryWindowTest.kt` : six cas couvrant ces règles et les timestamps extrêmes (`Long.MAX_VALUE`). Aucun accès Android réel ou test appareil n'a été exécuté.

## Lot 520 — inbox de captures

**AUDITÉ — PROTECTION EXISTANTE**

`CaptureInboxValueParser` n'accepte que des URI `file:` absolues avec un chemin non vide. Il conserve les lignes valides d'une liste partiellement corrompue tout en signalant la corruption ; les types inattendus, JSON invalide, URI `content:` et chemins relatifs sont signalés comme corrompus. Les doublons sont dédupliqués.

La garde d'export ZIP considère toute entrée en attente ou corrompue comme non résolue et bloque l'export ; les files d'analyse des autres profils sont également examinées.

**À FAIRE :** tests instrumentés de redémarrage après quarantaine et vérification physique de chaque URI conservée.

## Lot 521 — surveillance du jeu et permission Usage Access

**AUDITÉ — PROTECTION EXISTANTE**

La détection vérifie Usage Access avant chaque lecture. Si l'accès est révoqué entre le contrôle AppOps et la requête système, `SecurityException` est traitée comme accès indisponible et le curseur d'événements est réinitialisé. Le calcul de fenêtre et l'état foreground sont protégés par verrou.

**À FAIRE :** tests appareils sur Android 14/15/16 : révocation pendant surveillance, réactivation, changement d'heure, arrêt forcé et redémarrage du service.

## Lot 522 — travaux bloqués et décisions restantes

- OCR Robot complet : **BLOQUÉ**, corpus anonymisé annoté nécessaire avant d'associer bonus/compétences à plusieurs robots.
- Départ/exclusion Alliance : **À DÉCIDER**, règles R4/R5 et succession du dernier R5 à préciser avant toute RPC transactionnelle.
- Transfert téléphone → tablette : **NON VALIDÉ**, nécessite le parcours réel sur appareils et l'ouverture des captures restaurées.
- Restauration ancienne progression Coach : tests instrumentés encore requis.

## Bilan

- **FAIT :** deux suites unitaires ciblées ajoutées (pagination cloud et fenêtre UsageStats).
- **AUDITÉ :** parseur inbox, garde d'export et comportement Usage Access.
- **NON EXÉCUTÉ :** tests, lint, build, GitHub Actions et APK.
- Aucune donnée joueur, capture, archive cloud, secret ou migration Supabase distante modifiée.
- `main` reste intact ; K/N réservés à la validation finale et à l'APK.
