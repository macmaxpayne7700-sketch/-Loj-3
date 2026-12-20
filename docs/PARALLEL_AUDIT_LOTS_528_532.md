# Lots 528 à 532 — archives cloud, transfert et catalogue

Branche : `android/rebuild-from-main`
Base : `8621ea2fa2a9c659fa4f88d7691f6a2b4ce0ba03`

## Lot 528 — compatibilité des profils cloud historiques

**AUDITÉ — COUVERTURE DE TEST EXISTANTE**

L'enveloppe `CloudGameAccountProfilePayload` accepte les anciennes lignes contenant directement le profil joueur. L'absence de progression Coach reste explicitement `null), sans créer une progression vide. Dès qu'un marqueur d'enveloppe apparaît, une version invalide ou un contenu mal formé est rejeté plutôt que rétrogradé silencieusement en ancien format.

Tests présents : aller-retour profil + Coach, ancienne ligne sans progression, identifiant de profil incohérent, version inconnue et marqueur mal formé. Tests non exécutés.

## Lot 529 — vérification de l'archive cloud

**AUDITÉ — GARDE D'INTÉGRITÉ**

La vérification de l'historique compare le chemin exact de l'objet et son SHA-256 à l'archive envoyée. Une simple réussite de l'envoi ou une ligne d'historique différente ne suffit pas à annoncer une archive vérifiée. La pagination avance selon le nombre brut de lignes Storage, même si certaines lignes sont filtrées côté client ; dépassement d'entier et pages répétées sont refusés.

Tests existants couvrent chemin/hash, pagination, taille annoncée et dépassement. La validation réelle du transfert téléphone → cloud → tablette reste à faire sur deux appareils.

## Lot 530 — adoption et identité du propriétaire

**AUDITÉ — GARDE CONSERVÉE**

L'adoption d'un profil historique exige une confirmation explicite, une archive ZIP vérifiée, une empreinte de profil inchangée et une session lue dans la section protégée par le verrou de stockage. Le profil n'est pas réécrit lors de l'adoption ; seul le registre de propriété est engagé durablement. Les tests existants couvrent archive modifiée, profil modifié, session absente et erreur fatale du fournisseur de session.

Aucun changement de propriétaire ni de compte effectué.

## Lot 531 — catalogue de progression

**TESTS AJOUTÉS — NON EXÉCUTÉS**

Deux tests ajoutés à `ProgressionCatalogTest.kt` pour le Bureau du directeur (Warden's Office) :
- niveaux standard continus 2 à 30, source, date de consultation, prérequis et confiance communautaire présents ;
- niveaux Forticlad au-delà de 30 exclus du catalogue standard.

Les coûts restent explicitement communautaires, pas vérifiés en jeu. La date de source du catalogue est `2026-11-25` ; elle doit être rafraîchie et les montants comparés au jeu avant de présenter ces valeurs comme actuelles.

## Lot 532 — OCR Robot et capture

**AUDITÉ — PAS DE PARSEUR SPÉCULATIF**

Le parseur ne fusionne pas des statistiques situées sur des lignes ou cartes ambiguës. Les alias connus sont normalisés ; les champs non explicitement lisibles restent incertains. Les gardes de sauvegarde continuent de bloquer l'export si une inbox, une file ou une quarantaine de capture reste non résolue.

Extraction complète des bonus et compétences : toujours bloquée par l'absence d'un corpus anonymisé annoté. Vérification des captures et de la restauration finale : appareils réels requis.

## Bilan

- **FAIT :** deux tests supplémentaires écrits sur le catalogue du Warden's Office.
- **AUDITÉ :** compatibilité cloud historique, intégrité des archives, adoption liée au compte, prudence OCR/captures.
- **NON EXÉCUTÉ :** aucun test, lint, build, GitHub Actions ou APK.
- Aucune donnée joueur, archive cloud, capture, propriété de profil, secret ou migration Supabase distante modifiée.
- `main` intact ; K/N réservés à la validation finale et à l'APK.
