# Groupe 6473–6512 — reproductibilité des builds et chaîne de livraison Android

Branche : `android/rebuild-from-main`
Dépôt : `macmaxpayne7700-sketch/-Loj-3`

## Périmètre inspecté

- `android/settings.gradle.kts`
- `android/build.gradle.kts`
- `.github/workflows/android-apk.yml`
- `.github/workflows/android-visual-check.yml`
- `.github/workflows/nightly-android-checks.yml`
- recoupement avec `android/app/build.gradle.kts` (configuration release et versions)

## Défaut confirmé — versionCode du contrôle visuel incompatible avec une mise à jour Release

Le workflow `android-apk.yml` produit l'APK Release avec :

- `VERSION_CODE = 4000 + GITHUB_RUN_NUMBER`

Le workflow `android-visual-check.yml`, dont le commentaire promet une mise à jour sans désinstallation, produit le même applicationId et utilise la même signature stable, mais définit :

- `VERSION_CODE = 3000 + GITHUB_RUN_NUMBER`

Les `GITHUB_RUN_NUMBER` sont propres à chaque workflow ; ils ne constituent pas un compteur commun. Un appareil ayant une Release avec un versionCode supérieur au versionCode de l'APK visuel ne peut pas installer cet APK comme mise à jour : Android refuse une version inférieure. La promesse « mise à jour sans désinstallation » n'est donc pas garantie et sera normalement fausse après installation d'une Release issue de la plage 4000+.

La correction doit définir une stratégie unique et monotone entre les trois workflows (Release, visuel et manuel), sans permettre qu'une future Release ait un versionCode inférieur à un APK de contrôle installé. Il ne faut pas simplement augmenter le préfixe visuel sans modifier aussi la stratégie Release.

## Risque de reproductibilité — distributions Gradle téléchargées sans vérification de somme

Les workflows `android-apk.yml` et `android-visual-check.yml` téléchargent directement `gradle-8.11.1-bin.zip` puis le décompressent, sans vérifier une somme SHA-256 connue ni utiliser le wrapper Gradle du dépôt dans les étapes examinées. Le numéro de version est fixé, mais l'intégrité de l'archive téléchargée n'est pas vérifiée par le script.

Mesure recommandée : utiliser le Gradle Wrapper versionné et vérifier sa distribution via `distributionSha256Sum`, ou vérifier explicitement la somme officielle de l'archive avant extraction. Les changements doivent être cohérents entre tous les workflows Android.

## Écarts entre workflows

- `android-apk.yml` exécute les tests unitaires Release et lint Release avant l'APK Release signé.
- `android-visual-check.yml` compile un APK Release signé sans exécuter les tests, ce qui est indiqué dans son nom d'étape mais doit rester clairement distinct d'une validation complète.
- `nightly-android-checks.yml` exécute les tests Debug et assemble un APK Debug ; il ne valide pas le même variant que la livraison Release.
- Les trois workflows ont des procédures SDK et des périmètres différents. La campagne finale doit préciser quel workflow constitue le gate de livraison et quels contrôles sont seulement visuels ou de développement.

## Contrôles rassurants

- Les plugins Android/Kotlin et les versions directes de dépendances relevées dans les fichiers Gradle sont explicitement versionnés.
- Les dépôts de dépendances sont centralisés dans `settings.gradle.kts` avec `FAIL_ON_PROJECT_REPOS`.
- Les workflows Android sont déclenchés manuellement et limités à la branche de chantier.
- Le workflow de livraison exige les quatre secrets de signature, valide le keystore et refuse explicitement de publier un APK debug à la place d'une Release.
- L'étape Release vérifie la signature, l'alignement, les métadonnées et le SHA-256 de l'APK produit.

## Décision

Aucun changement de workflow ou de versionnement n'est appliqué dans ce groupe. La stratégie de versionCode doit être conçue globalement pour éviter à la fois le refus d'installation du contrôle visuel et le refus d'une future Release après ce contrôle. La sécurisation Gradle doit également être harmonisée avec le wrapper et la somme officielle.

## Vérifications finales à ajouter (non exécutées)

- Vérifier mathématiquement les versionCode de chaque workflow pour tous les ordres d'exécution pertinents.
- Vérifier qu'un APK visuel peut réellement mettre à jour une Release déjà installée, puis qu'une Release ultérieure peut mettre à jour l'APK visuel.
- Vérifier la somme SHA-256 de la distribution Gradle ou la configuration de vérification du wrapper.
- Vérifier que les gates de livraison Release couvrent tests, lint, signature, alignement, métadonnées et artefact.
- Vérifier les permissions minimales des workflows et l'usage des actions tierces dans une revue supply-chain dédiée.

## Exécution

- Audit statique uniquement.
- Aucun test, lint, build, compilation, APK ou workflow GitHub Actions exécuté.
- Aucune écriture Supabase ou production.
- Aucun changement sur le dépôt GitHub 1.
