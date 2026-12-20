# Inventaire central des ressources visuelles

Cet inventaire regroupe les images présentes dans le dépôt afin d'éviter les fichiers visuels isolés et les suppressions accidentelles.

**Branche examinée :** `android/rebuild-from-main`  
**Règle :** aucune image n'est supprimée ou déplacée tant que son contenu et ses références dans le code ne sont pas établis.

## Vue d'ensemble

| Emplacement | Nombre | Rôle observé |
|---|---:|---|
| Racine | 6 | Captures JPG datées du 22 novembre 2026 ; contenu à identifier |
| `public/assets/aistudio/` | 10 | Captures JPG provenant d'AI Studio ; usage à confirmer |
| `src/assets/images/` | 5 | Visuels applicatifs et guides |
| `public/favicon.ico` | 1 | Favicon public conservé |
| **Total** | **22** | |

L'arbre Git a été comparé par SHA de blob : aucun doublon exact entre ces images après retrait de la copie racine du favicon.

## Captures isolées à la racine

| Fichier | Taille (octets) | Statut |
|---|---:|---|
| `Screenshot_2026-11-22-13-55-38-94_9ec5bd080cd1e1de4764a9021bbf5fa0.jpg` | 1 504 660 | À identifier |
| `Screenshot_2026-11-22-13-55-41-52_9ec5bd080cd1e1de4764a9021bbf5fa0.jpg` | 1 474 716 | À identifier |
| `Screenshot_2026-11-22-13-55-45-48_9ec5bd080cd1e1de4764a9021bbf5fa0.jpg` | 1 326 610 | À identifier |
| `Screenshot_2026-11-22-13-55-51-39_9ec5bd080cd1e1de4764a9021bbf5fa0.jpg` | 1 497 555 | À identifier |
| `Screenshot_2026-11-22-13-55-53-75_9ec5bd080cd1e1de4764a9021bbf5fa0.jpg` | 1 508 709 | À identifier |
| `Screenshot_2026-11-22-13-55-57-33_9ec5bd080cd1e1de4764a9021bbf5fa0.jpg` | 1 738 898 | À identifier |

**Total racine : 9 047 148 octets (8,63 MiB).** Elles restent à la racine pour le moment ; ne pas les supprimer sur la seule base de leur nom.

## Ressources publiques AI Studio

Toutes sont dans `public/assets/aistudio/` et restent en place.

| Fichier | Taille (octets) |
|---|---:|
| `Screenshot_2026-11-21-21-04-16-75_40deb401b9ffe8e1df2f1cc5ba480b12_4de8622b.jpg` | 537 193 |
| `Screenshot_2026-11-21-21-24-41-02_40deb401b9ffe8e1df2f1cc5ba480b12_dc537a7d.jpg` | 420 616 |
| `Screenshot_2026-11-21-21-54-37-32_a4aeea5e66cec0de6bdc2b041e86807b_c9c91281.jpg` | 699 449 |
| `Screenshot_2026-11-21-21-54-41-72_a4aeea5e66cec0de6bdc2b041e86807b_d98410e8.jpg` | 773 488 |
| `Screenshot_2026-11-21-21-56-11-56_a4aeea5e66cec0de6bdc2b041e86807b_5aaf5651.jpg` | 622 777 |
| `Screenshot_2026-11-21-22-14-05-78_40deb401b9ffe8e1df2f1cc5ba480b12_ab739c4b.jpg` | 440 953 |
| `Screenshot_2026-11-21-22-14-39-48_40deb401b9ffe8e1df2f1cc5ba480b12_72ccd87f.jpg` | 874 489 |
| `Screenshot_2026-11-21-22-28-26-40_40deb401b9ffe8e1df2f1cc5ba480b12_0e88bb9f.jpg` | 633 362 |
| `Screenshot_2026-11-21-22-29-35-69_40deb401b9ffe8e1df2f1cc5ba480b12_d7c0b4f8.jpg` | 527 717 |
| `Screenshot_2026-11-21-23-52-09-99_40deb401b9ffe8e1df2f1cc5ba480b12_b632843e.jpg` | 437 724 |

## Ressources applicatives

Toutes sont dans `src/assets/images/`. Le manifeste web référence le crest et la configuration Vite copie le répertoire `src/assets` dans la sortie de build ; ne pas déplacer ce dossier sans revoir ces mécanismes.

| Fichier | Taille (octets) | Rôle apparent |
|---|---:|---|
| `app_crest_1795282256452.jpg` | 669 486 | Emblème / icône applicative |
| `guide_step1_pwa_1795289217529.jpg` | 394 423 | Guide installation PWA |
| `guide_step2_github_apk_1795289218228.jpg` | 311 723 | Guide récupération APK GitHub |
| `guide_step3_android_install_1795289218572.jpg` | 454 554 | Guide installation Android |
| `tactical_arena_banner_1795282256499.jpg` | 867 164 | Bannière tactique |

## Favicon

- `public/favicon.ico` est conservé comme unique copie.
- La copie `favicon.ico` à la racine avait le même SHA de blob Git ; elle a été supprimée.
- Le fichier public reste dans `public/`, emplacement adapté à la copie Vite vers `dist/`.

## Vérification des références dans le code

Une recherche de noms de fichiers exacts a été faite dans les composants, l'application, les données, les traductions, les utilitaires et les fichiers de configuration examinés de cette branche.

**Références confirmées**
- `src/assets/images/app_crest_1795282256452.jpg` est référencé dans `src/App.tsx` et dans `public/manifest.webmanifest`.
- `src/assets/images/tactical_arena_banner_1795282256499.jpg` est référencé dans `src/components/AdviceView.tsx`.
- `vite.config.ts` copie tout `src/assets/` vers `dist/src/assets/`.

**Aucune référence littérale par nom de fichier trouvée dans les fichiers applicatifs examinés**
- Les six captures JPG à la racine.
- Les dix captures de `public/assets/aistudio/`.
- Les trois images de guide dans `src/assets/images/`.

Ce résultat ne prouve pas que ces fichiers sont inutilisés : ils peuvent être appelés par URL construite, documentation, contenu externe ou autre mécanisme. Ils restent donc conservés. Une suppression ne sera envisagée qu'après inspection visuelle et vérification complémentaire de leurs usages.

## Étapes restantes

- [ ] Identifier visuellement les six captures à la racine.
- [ ] Rechercher les références exactes des dix captures AI Studio dans le code de la branche.
- [ ] Vérifier les usages des cinq images applicatives avant tout déplacement.
- [ ] Si des images sont réellement inutilisées, déplacer vers une archive documentaire dédiée ou supprimer après confirmation par références et historique.
- [ ] Garder les données privées et les sauvegardes des joueurs hors du dépôt Git.



## Icônes Android (périmètre distinct des 22 ressources web ci-dessus)

Dans `android/app/src/main/res/drawable/`, la cible contient :
- `ic_launcher.xml` : icône de base actuelle.
- `ic_launcher_spring.xml`, `ic_launcher_summer.xml`, `ic_launcher_autumn.xml`, `ic_launcher_winter.xml` : quatre variantes saisonnières.

`SeasonalLauncherIconTest` vérifie la correspondance des douze mois avec ces quatre alias. L'ancienne branche historique contenait aussi `ic_launcher_viking.xml`, mais cette ressource n'existe plus dans la cible et aucun alias/test actuel ne l'active. Elle n'est pas réintroduite sans décision produit explicite.

Ces cinq ressources XML Android ne sont pas comprises dans le total de 22 fichiers visuels web listés plus haut.
