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

## Décision

**Ne pas implémenter une boutique ni un faux verrouillage de fonctionnalités à ce stade.** Le périmètre commercial reste à spécifier : contenu exact des packs, achat unique ou abonnement, distribution Google Play ou autre, rattachement au compte, fonctionnement hors ligne et politique de restauration/remboursement.

Avant toute implémentation, définir :
1. la liste des packs et les fonctionnalités incluses ;
2. les identifiants de produits et le modèle de paiement ;
3. la source d'autorité des droits (validation serveur, jamais une simple préférence locale) ;
4. la restauration après réinstallation/changement d'appareil ;
5. la révocation en cas de remboursement et le comportement hors ligne ;
6. la règle de non-régression : les fonctions de base et les données des joueurs restent accessibles sans achat.

Aucune dépendance de paiement ajoutée. Aucun écran modifié. Aucun changement Supabase. Aucun test, build, APK ou workflow Actions lancé.

## Statut

- Inventaire technique : effectué pour les dix contrôles ci-dessus.
- Architecture commerciale : à spécifier.
- Implémentation : non commencée, volontairement.
- Validation : non exécutée.
