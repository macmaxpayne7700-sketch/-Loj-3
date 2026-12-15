# Lots 668–677 — réconciliation des dépôts et préparation de la validation finale

Branche cible : `android/rebuild-from-main`
Dépôt historique : `Macfly125/Land-of-jail-assistante-`
Dépôt cible : `macmaxpayne7700-sketch/-Loj-3`

Comparaison des arbres GitHub effectuée entre le `main` du dépôt historique et `android/rebuild-from-main` du dépôt cible. Les SHA des blobs ont été comparés sur les chemins communs.

## Groupe I — réconciliation (lots 668–672)

### Lot 668 — comparaison des fonctionnalités historiques
**AUDIT STRUCTUREL EFFECTUÉ, PARITÉ MÉTIER À COMPLÉTER.** Le `main` historique contient 81 fichiers suivis dans l'arbre consulté. La branche de travail cible en contient 416. Les 81 chemins historiques sont présents dans la branche cible sauf deux éléments de présentation/ressource (`Image` et `favicon.ico`) qui ne sont pas dans l'arbre Android cible. Les différences de contenu sur les chemins communs sont concentrées dans 18 fichiers, dont MainActivity, LandsOfJailOcrParser, GameModels, les écrans principaux, le manifeste et les workflows. Ce constat montre une reprise et une évolution du socle, mais ne prouve pas à lui seul que chaque comportement de l'ancienne APK est conservé.

### Lot 669 — branches et doublons
**À TERMINER.** Cette comparaison confirme la branche cible demandée et le dépôt historique, mais ne constitue pas un inventaire exhaustif de toutes les branches distantes ni des noms de branches d'audit en doublon. Le travail consolidé reste sur `android/rebuild-from-main`.

### Lot 670 — classification port / remplacement / manquant
**PARTIEL.** Les ajouts structurants visibles sur la branche cible comprennent notamment Alliance, écrans Héros/Robots/Ressources/Paramètres, archive de profils, propriété des profils, Coach de progression, OCR prétraitement/portraits/Tesseract, captures durables, notifications et nombreux tests. Les 18 fichiers communs modifiés doivent être comparés fonctionnellement et non simplement remplacés par leurs anciennes versions. Les ressources `Image` et `favicon.ico` sont absentes de l'arbre cible mais ne sont pas des preuves d'une fonctionnalité Android manquante.

### Lot 671 — migrations locales vs état distant
**LOCAL SEULEMENT.** Le dépôt de travail contient des migrations SQL récentes. Elles ont été inspectées dans les lots précédents, mais aucune comparaison fiable de leur historique avec le schéma réellement déployé n'a été effectuée. Ne pas pousser ni appliquer de migration dans le cadre de cet audit.

### Lot 672 — index de parité
**À CONSTRUIRE.** Les rapports lots 628–677 et l'issue #5 constituent le registre courant, mais il manque encore une matrice fonctionnelle exhaustive (fonction historique → fichier actuel → test → preuve sur appareil).

## Groupe J — préparation finale (lots 673–677)

### Lot 673 — matrice de tests
**À FAIRE.** Des tests unitaires/Robolectric existent pour de nombreux modules, mais ils n'ont pas été exécutés dans cette session. Il faut une exécution contrôlée, un relevé des résultats et la correction des échecs avant toute validation APK.

### Lot 674 — instrumentation et injection de pannes
**À FAIRE.** Les tests existants couvrent plusieurs cas de concurrence et d'intégrité. Il reste à compléter l'instrumentation pour interruption réseau, arrêt de processus, changement de compte, archive tronquée, stockage saturé et restauration interrompue.

### Lot 675 — transfert réel téléphone → cloud → tablette
**BLOQUÉ JUSQU'À ESSAI UTILISATEUR SUR DEUX APPAREILS.** Le téléphone source doit rester intact et allumé jusqu'à vérification sur tablette. Ne pas désinstaller l'application tablette, ne pas effacer de données et ne pas annoncer la migration réussie avant contrôle des profils, progression, Alliance, ressources et captures.

### Lot 676 — signature, versionCode et installation en mise à jour
**À VALIDER EN PHASE FINALE.** Le code de version a déjà été corrigé pour dépasser l'ancienne version installée. La signature de publication, le keystore et la capacité d'installation par-dessus l'application tablette doivent être vérifiés avec l'APK final. Aucun APK intermédiaire ne doit être produit.

### Lot 677 — porte de sortie K/N
**NON AUTORISÉE À CE STADE.** Le gate final reste fermé jusqu'à la matrice de tests exécutée, aux essais appareil, à la restauration vérifiée, à la signature confirmée et à la revue des régressions. Le seul APK à produire sera celui de la livraison finale.

## Résumé exact
- Réconciliation structurelle : effectuée entre le dépôt historique `main` et la branche de travail cible.
- Parité comportementale : incomplète; nécessite une matrice par fonctionnalité et des tests.
- Tests/build/lint/Actions : non exécutés pendant cette série.
- APK : aucun généré.
- Supabase distant : aucune modification, aucune migration appliquée.
- Données joueurs, captures et archives : aucune suppression.
- `main` du dépôt cible : laissée intacte.
