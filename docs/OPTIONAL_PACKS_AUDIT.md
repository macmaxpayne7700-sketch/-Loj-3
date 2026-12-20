# Audit du groupe M — packs facultatifs

Date : 13 décembre 2026  
Branche auditée : `android/rebuild-from-main`  
Révision de départ : `61be457889aa91fac8908ecd51e26eed74ad8388`

## Résultat

Aucun système de packs facultatifs achetables n'est actuellement identifié dans l'application Android. L'audit de l'arborescence et des fichiers de référence montre des catalogues métier de données de jeu, mais pas un catalogue de produits commerciaux ni un mécanisme d'achat.

## Contrôles effectués

| Contrôle | Fichiers / preuve | Résultat |
|---|---|---|
| M.1 — Module ou package dédié | Arbre Git récursif Android | Aucun package/module `pack`, `purchase` ou `billing` repéré. |
| M.2 — Dépendance de paiement | `android/app/build.gradle.kts` | Aucune dépendance Google Play Billing repérée. |
| M.3 — Modèle de produit/pack | Arbre `model/` | Aucun modèle d'offre, SKU, achat ou entitlement repéré. |
| M.4 — Catalogue existant | `ForticladCostCatalog.kt`, `ProgressionCatalog.kt`, `ResearchCatalog.kt`, `TroopTrainingCatalog.kt` | Ce sont des références/coûts de jeu et des données de calcul, pas des packs achetables. |
| M.5 — Interface boutique | `DashboardScreen.kt`, `SettingsScreen.kt` | Aucun parcours boutique/achat/restauration d'achat identifié dans les écrans inspectés. |
| M.6 — Vérification d'entitlement serveur | Sources Android et fonctions Supabase présentes dans l'arbre | Aucun flux d'achat ou de validation de droit lié à un produit identifié. |
| M.7 — Restauration d'achat | Sources Android | Aucun mécanisme de restauration d'achats identifié. |
| M.8 — Révocation/remboursement | Sources Android / fonctions serveur | Aucun traitement lié aux remboursements ou à la révocation d'un pack identifié. |
| M.9 — Isolation des données | Modèle multi-profils et dépôt de sauvegarde | Aucun lien pack/profil n'existe à préserver ou à migrer actuellement. |
| M.10 — Dépendance au compte | `SupabaseAuthRepository.kt` | L'authentification existe, mais elle ne constitue pas à elle seule une preuve d'achat ou un droit d'accès à un pack. |

## Périmètre commercial confirmé — GamerMall

L'utilisateur a désigné `https://www.gamermall.net/global/loj/recharge` comme le site d'achat à proposer depuis l'application.

La page GamerMall consultée présente des recharges de **Gold Cuffs** (0,99 USD à 999,99 USD). Elle précise que les Gold Cuffs servent à acheter les packs dans le jeu et que les achats réalisés sur la page ne sont crédités aux points VIP et au cumul des recharges qu'au moment où la monnaie est dépensée en jeu. Le paiement et la livraison relèvent du site externe.

Décision d'intégration : proposer un accès externe depuis les paramètres de l'application, sans collecter de coordonnées bancaires, sans reproduire le catalogue de prix dans l'application et sans prétendre confirmer un paiement ou un crédit. L'application ouvre l'URL HTTPS exacte dans le navigateur ou l'application web compatible.

## Décision et limites

**Ne pas créer un système de paiement interne ni un faux verrouillage de fonctionnalités.** Le site GamerMall est le parcours d'achat retenu. Aucun mécanisme d'API/retour de commande ou de preuve d'achat n'a été identifié dans l'audit ; l'application ne doit donc pas afficher de statut d'achat supposé.

À confirmer ultérieurement si l'on souhaite aller au-delà du simple lien : API officielle de vérification, retour de commande, association fiable du User ID/serveur/personnage, prise en charge des erreurs de livraison et support. Ne jamais demander le mot de passe du jeu dans l'application.

Règle de non-régression : les fonctions de base et les données des joueurs restent accessibles sans achat. Aucun changement Supabase. Aucun test, build, APK ou workflow Actions lancé.

## Statut

- Inventaire technique : effectué pour les dix contrôles ci-dessus.
- Fournisseur / destination d'achat : GamerMall confirmé par l'utilisateur.
- Raccourci externe dans Paramètres : ajouté sur la branche d'audit.
- Paiement intégré / validation de commande : non implémentés et non supposés.
- Validation : non exécutée.