# Groupe 6553–6592 — audit du transport réseau et de la configuration de sécurité Android

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`

## Périmètre inspecté

- `android/app/build.gradle.kts`
- `android/app/src/main/AndroidManifest.xml`
- `android/gradle.properties`
- `android/build.gradle.kts`
- `android/settings.gradle.kts`
- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`
- `.github/workflows/android-apk.yml`
- `.github/workflows/android-visual-check.yml`

## Résultat

Aucune vulnérabilité exploitable nouvelle n'a été démontrée dans le périmètre inspecté. Aucun correctif de code n'a donc été appliqué pour éviter une modification spéculative.

### Contrôles positifs

1. **Transport Supabase** : l'URL de base est HTTPS (`https://cegtwxvidiiqgyfqzdix.supabase.co`). Les appels d'authentification, de synchronisation et de stockage observés construisent leurs requêtes à partir de cette URL.
2. **Trafic HTTP en clair** : le manifeste ne déclare pas `usesCleartextTraffic=true`. Avec la cible Android 35, le comportement plateforme par défaut interdit le trafic cleartext pour cette application. L'absence d'un fichier Network Security Config explicite n'est donc pas, à elle seule, une preuve d'autorisation HTTP en clair.
3. **Session locale** : les jetons d'accès et de renouvellement sont chiffrés avec AES/GCM/NoPadding ; la clé est créée et conservée dans Android Keystore. Le stockage utilise `commit()` et vérifie le résultat.
4. **Transfert TUS** : le client dédié désactive les redirections HTTP et HTTPS afin d'éviter de rejouer le corps d'une archive privée vers un autre hôte.
5. **Clé Supabase** : le code documente que la publishable key est publique et qu'aucune service_role key ne doit être intégrée à l'application. La clé observée est utilisée comme clé publique d'API, pas comme secret serveur.
6. **Signature Release** : la configuration Gradle n'active la signature stable que si les quatre variables d'environnement nécessaires sont présentes. Le workflow Release vérifie la présence des secrets, décode le keystore dans le répertoire temporaire du runner et valide le keystore/alias avant compilation. Le contrôle final vérifie la signature de l'APK.
7. **Sauvegardes Android** : `allowBackup=false` est configuré dans le manifeste.
8. **Dépendances Android** : les versions des bibliothèques déclarées sont explicites ; aucun fichier de configuration ne contient de mot de passe de signature ou de keystore.

### Points à garder en dette technique (non classés comme vulnérabilités confirmées)

- Le type de build Release conserve `isMinifyEnabled = false`. Cela signifie que R8 n'effectue ni réduction ni obfuscation du code Release. C'est une décision de taille/maintenance et de protection contre l'analyse statique, mais l'obfuscation ne doit jamais être considérée comme une frontière de sécurité.
- Aucun Network Security Config explicite n'est présent. Le comportement actuel repose sur les valeurs par défaut Android associées à la cible 35 ; une politique explicite pourrait rendre l'intention plus visible, mais doit être conçue avec les besoins éventuels de certificats locaux et de débogage.
- Les workflows récupèrent les secrets GitHub sans les afficher dans les logs ; aucune fuite de valeur n'a été observée dans les fichiers inspectés. L'audit ne peut toutefois pas vérifier la configuration réelle des secrets dans les paramètres GitHub.
- La validation `keytool -list` confirme le keystore et l'alias, mais ne démontre pas à elle seule que le mot de passe de clé privée permet la signature. L'étape Gradle puis la vérification APK constituent les contrôles ultérieurs.

## Décision

- Correctif de code : aucun (aucun défaut certain démontré).
- Migration Supabase / SQL / RLS : aucune.
- Données de production : aucune modification.
- Tests, lint, compilation, build, APK et GitHub Actions : non exécutés, conformément à la consigne de différer la campagne globale jusqu'à la fin des lots.
- GitHub 1 : non consulté pour écriture et non modifié.

## Suite

Poursuivre avec un nouveau périmètre fonctionnel distinct. Les observations de dette technique ci-dessus devront être réévaluées avec les contraintes de distribution et de compatibilité avant tout changement.
