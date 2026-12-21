# Groupe H — porte d'entrée d'authentification obligatoire

Date : 22 décembre 2026  
Branche : `android/rebuild-from-main`

## Défaut constaté

Le flux racine `LandsOfJailApp.kt` autorisait encore un mode découverte de deux minutes lorsque l'utilisateur n'avait pas de session. Ce comportement contredisait la décision produit la plus récente : aucune fonction de l'application avant inscription ou connexion.

## Correction

- La surface principale de l'application n'est montée que si un identifiant Supabase valide est présent et que la session a été vérifiée.
- Sans session, l'utilisateur ne voit que la porte d'entrée avec inscription/connexion.
- Au retour au premier plan, l'accès est fermé pendant la revalidation de session.
- Une session expirée, invalide ou appartenant à un autre compte ferme l'accès ; aucune fenêtre découverte n'est réouverte.
- La carte d'authentification reste utilisable pour se connecter ou créer un compte.
- Les textes de la porte d'entrée ne parlent plus d'une période de découverte.
- L'ancien composant local de minuterie invité et son test ont été supprimés.
- Un test unitaire couvre le message d'accès obligatoire dans les sept langues de l'interface.

## Point restant

La langue de la porte d'entrée est encore déterminée automatiquement à partir de la langue du système. Le choix explicite de langue avant inscription doit être traité dans le parcours de première ouverture, sans exposer les autres fonctions.

## Validation

Le contrôle statique confirme que `LandsOfJailApp.kt` ne référence plus `GuestAccessGate`, `guestWindow` ou l'étiquette de découverte. Le test `AuthGateTextTest` est ajouté, mais aucun test, compilation, lint, workflow, capture PNG ou APK n'a été exécuté dans cette vague.
