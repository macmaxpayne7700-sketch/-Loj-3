# Audit parallèle 6713–6792 — transport HTTP Android et résilience des appels distants

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`

## Périmètre inspecté

- `android/app/src/main/java/com/landsofjail/assistant/data/GeminiAssistantRepository.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/SupabaseAuthRepository.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/GiftCodeRepository.kt`
- `src/utils/api.ts`
- `api/[...path].ts`
- `api/health.ts`
- `supabase/functions/send-alliance-push/index.ts`

## Risque confirmé : redirections automatiques sur les requêtes Coach contenant des captures

`GeminiAssistantRepository` construit un client OkHttp partagé avec `followRedirects(true)`. Ce client est utilisé pour les appels backend `/api/analyze-screenshot` et `/api/advice`, ainsi que pour des téléchargements de guides externes.

L'analyse de capture transmet un champ `imageBase64` dans le corps POST. Une réponse de redirection du backend peut donc être suivie automatiquement par OkHttp. Selon le statut de redirection et le comportement de replay du corps, une requête contenant une capture pourrait être rejouée vers l'hôte indiqué par la redirection. Le code ne fixe pas de politique d'hôte pour ces redirections.

Ce constat est un risque de confidentialité et de frontière de confiance ; il ne démontre pas qu'un serveur tiers a effectivement reçu des captures.

**Correction recommandée :** séparer le client backend du client de récupération des guides. Désactiver les redirections sur le client backend ; garder les redirections nécessaires aux sites de guides uniquement, idéalement avec une politique de destination explicite. Aucun patch appliqué ici, car le client est partagé entre ces deux usages et une modification directe pourrait casser les téléchargements externes.

## Point de robustesse : appels OkHttp synchrones dans des fonctions suspendues

Dans `GeminiAssistantRepository`, certains appels utilisent `newCall(...).execute()` directement dans `withContext(Dispatchers.IO)`, alors qu'une primitive `executeCancellable()` existe déjà pour l'analyse de capture. Les appels concernés incluent catalogue héros, détails, conseils et plusieurs récupérations de guides.

Dans `SupabaseAuthRepository`, de nombreux appels réseau synchrones sont également effectués dans des blocs `withContext(Dispatchers.IO)`. Le code ne relie pas systématiquement l'annulation de la coroutine à `Call.cancel()`, contrairement au helper cancellable présent dans le dépôt Gemini.

Conséquence à valider : lors d'un changement d'écran, d'une déconnexion ou de l'annulation d'une tâche appelante, certaines opérations réseau peuvent continuer jusqu'à leur fin ou leur timeout au lieu d'être annulées immédiatement. Le timeout borne la durée mais ne remplace pas l'annulation coopérative.

**Correction recommandée :** centraliser un helper suspendu qui enregistre `invokeOnCancellation { call.cancel() }`, puis migrer les appels par lots et vérifier le traitement des `CancellationException`. Aucun remplacement massif effectué dans cet audit afin d'éviter une modification transversale non testée des nombreuses opérations Supabase.

## Contrôles positifs observés

- Les clients OkHttp définissent des délais de connexion et de lecture.
- Le client TUS de Supabase désactive les redirections HTTP et HTTPS ; le commentaire associe explicitement ce choix à la protection du corps ZIP privé.
- Le téléversement TUS valide séparément l'hôte de destination.
- Le dépôt des codes cadeaux borne la taille des réponses HTTP et préserve l'annulation ainsi que les erreurs JVM fatales dans son helper de collecte.
- Le client web `readApiJson` transforme les réponses non JSON en erreur diagnostique plutôt que de les traiter comme des données valides.
- La fonction Edge push vérifie l'utilisateur authentifié, l'auteur du message et le rang R4/R5 avant l'envoi ; elle filtre également les destinataires qui ne sont plus membres actifs.

## Décision

Aucun patch de code appliqué dans ce lot : les deux risques nécessitent une séparation propre des clients réseau et une migration cohérente des appels suspendus, avec tests dédiés. Le rapport documente les emplacements et la stratégie de correction sans introduire de régression potentielle.

## Vérification et limites

- Rapport d'audit uniquement.
- Aucun test, lint, build, compilation APK ou workflow GitHub Actions exécuté, conformément à la consigne de différer la validation globale.
- Aucune migration Supabase ni écriture de données de production.
- Les risques identifiés doivent être vérifiés par tests de redirection contrôlée et d'annulation coroutine lors de la campagne finale.
