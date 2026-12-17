# Groupe 5433–5472 — audit de la langue par profil

## Périmètre inspecté
- `AppLanguage` dans `model/GameModels.kt`.
- Sélecteur et traductions de `SettingsScreen.kt`.
- Sélecteur global et libellés de navigation dans `LandsOfJailApp.kt`.
- Changement de profil, création du snapshot et restauration de profil.
- Effet de sauvegarde locale et déclenchement de la synchronisation cloud.
- Tests existants de formatage et de messages du Coach.

## État confirmé
L'enum `AppLanguage` expose sept langues sélectionnables : FR, TR, RU, ZH, DE, EN et IT. Les sélecteurs basés sur `AppLanguage.entries` utilisent cette même liste.

Le code de langue est conservé dans `SavedPlayerProfile.languageCode`. Au démarrage, au changement de profil et après restauration, l'application retrouve la langue depuis ce champ ; un code inconnu retombe sur FR.

## Persistance : comportement cohérent
- `snapshotProfile` écrit `currentLang.code` dans le profil.
- Le `LaunchedEffect` d'autosauvegarde dépend explicitement de `currentLang`.
- La sauvegarde locale écrit le profil sérialisé sous verrou et vérifie la génération avant commit.
- Pour un profil déjà rattaché au compte connecté, la sauvegarde cloud est mise en file après le commit local ; les profils invités/non rattachés ne sont pas revendiqués automatiquement.
- Le changement de profil recharge sa propre langue, plutôt que de conserver celle du profil précédent.

Aucun défaut de perte de langue ou de mélange entre profils n'a été démontré dans les chemins examinés.

## Limite fonctionnelle à garder visible
Le japonais et le coréen existent dans certains textes de l'espace alliance et dans le fallback FCM, mais ne font pas partie de `AppLanguage`. Ils ne peuvent donc pas être choisis comme langue générale de l'application. L'interface générale prend en charge sept langues, pas neuf.

Ajouter JA/KO à l'enum reste un chantier de localisation distinct : il faudrait inventorier et compléter les fonctions de traduction et les `when(AppLanguage)` de l'ensemble des écrans avant de les rendre sélectionnables. Aucun ajout superficiel n'a été fait.

## Tests et couverture
Les tests consultés vérifient le formatage numérique et les messages d'échec du Coach pour les sept langues de l'enum. Aucun test d'intégration dédié au parcours complet « changer la langue → autosauvegarde → relancer/changer de profil » n'a été trouvé dans le périmètre inspecté. Ce manque est consigné pour la campagne de tests finale.

## Décision
Rapport seul : pas de patch nécessaire dans ce lot. Les mécanismes de persistance sont cohérents à la lecture du code ; le support général JA/KO est une fonctionnalité incomplète à traiter séparément.

## Vérification et limites
- Rapport relu après publication.
- Aucun test, lint, compilation, build, APK ou workflow Actions exécuté avant la fin des lots.
- Aucune migration, requête d'écriture Supabase ou modification de données de production.
- Dépôt de travail : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`.
- Le dépôt GitHub 1 `Macfly125/Land-of-jail-assistante-` n'a pas été modifié.
