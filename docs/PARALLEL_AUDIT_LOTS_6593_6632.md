# Groupe 6593–6632 — audit de reproductibilité des dépendances

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`

## Périmètre inspecté

- `android/app/build.gradle.kts`
- `android/build.gradle.kts`
- `android/settings.gradle.kts`
- `android/gradle.properties`
- arborescence complète du dépôt pour les fichiers Gradle Wrapper, catalogues de versions et mécanismes de verrouillage
- `.github/workflows/android-apk.yml`
- `.github/workflows/android-visual-check.yml`
- `.github/workflows/nightly-android-checks.yml`
- `package.json`
- `package-lock.json`

## Défauts et risques confirmés

### 1. Gradle Wrapper absent

Aucun `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties` ou distribution wrapper n'est présent dans le dépôt.

Les trois workflows Android téléchargent Gradle 8.11.1 dans leurs étapes CI, puis exécutent la commande globale `gradle`. Conséquences :
- un développeur ne peut pas lancer le build avec la commande canonique `./gradlew` ;
- les scripts locaux et les workflows doivent reproduire eux-mêmes l'installation ;
- la version attendue n'est pas portée par le mécanisme standard du projet.

Les workflows utilisent actuellement la même version déclarée, 8.11.1 ; le problème est l'absence de wrapper et non une divergence de version constatée.

### 2. Vérification d'intégrité absente pour une archive npm

Le lockfile npm est en version 3 et comporte 272 entrées de packages. Une entrée résolue ne contient pas de champ `integrity` :
- package : `serverless-http`
- version verrouillée : `4.0.0`
- archive : `https://registry.npmjs.org/serverless-http/-/serverless-http-4.0.0.tgz`

Les autres entrées inspectées qui possèdent une URL `resolved` ont un champ d'intégrité. Pour `serverless-http`, npm ne dispose donc pas de l'empreinte SRI enregistrée dans ce lockfile pour vérifier l'archive téléchargée. Il faut régénérer/valider cette empreinte depuis une source de confiance, pas en recopiant une valeur non vérifiée.

### 3. Verrouillage des dépendances Android non détecté

Aucun `gradle.lockfile`, `gradle/verification-metadata.xml` ni `gradle/libs.versions.toml` n'a été trouvé dans l'arborescence. Les dépendances directes Android sont explicitement versionnées ou pilotées par BOM, mais les résolutions transitives ne sont pas accompagnées d'un verrouillage global et d'une vérification de dépendances Gradle dans le dépôt.

## Contrôles positifs

- Le lockfile npm correspond aux dépendances directes et de développement actuellement déclarées dans `package.json`.
- Les versions Gradle 8.11.1 téléchargées par les trois workflows sont cohérentes entre elles.
- Les versions des plugins Android/Kotlin sont explicites dans `android/build.gradle.kts`.
- Aucun fichier de dépendances Gradle ou npm alternatif concurrent n'a été repéré.

## Décision

Aucun patch automatique appliqué : ajouter un wrapper exige de vérifier la distribution officielle et son SHA-256 ; ajouter le SRI de `serverless-http` exige de récupérer l'empreinte de confiance ; activer Gradle dependency locking/verification doit être fait avec une résolution maîtrisée des dépendances. Ces opérations ne doivent pas être simulées à partir des métadonnées locales.

- Correctif de code : aucun.
- Migration Supabase / SQL / RLS : aucune.
- Données de production : aucune modification.
- Tests, lint, compilation, build, APK et GitHub Actions : non exécutés, conformément à la consigne de différer la campagne globale.
- GitHub 1 : non modifié.

## Actions recommandées pour le chantier de stabilisation

1. Ajouter le Gradle Wrapper pour 8.11.1 avec checksum officiel vérifié.
2. Corriger l'entrée `serverless-http@4.0.0` après validation de son SRI depuis le registre officiel ou un environnement de confiance.
3. Enregistrer un baseline de dépendances Gradle, puis activer le verrouillage et la vérification d'intégrité sans modifier les versions résolues par inadvertance.
4. Ajouter ensuite une procédure de mise à jour régulière des dépendances avec revue des changements.

