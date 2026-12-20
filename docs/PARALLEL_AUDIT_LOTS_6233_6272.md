# Lots 6233–6272 — audit API publique, coûts Gemini et relais Web Share

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`

## Périmètre inspecté

- `server.ts` : Express, routes `/api/analyze-screenshot`, `/api/advice`, `/api/share-target`, `/api/shared-capture/:token`, cache d’analyse et relay mémoire.
- `api/[...path].ts` : adaptateur Vercel catch-all qui instancie `createApp(false)`.
- `api/health.ts` : fonction Vercel séparée.
- `vercel.json` : configuration de déploiement et durée des fonctions.
- `src/utils/api.ts` : parsing des réponses HTTP côté client.

## Défaut 1 — endpoints Gemini sans protection d’abus visible

**Constat confirmé dans le code examiné.**

Les routes POST `/api/analyze-screenshot` et `/api/advice` appellent des services externes (Gemini et plusieurs sources web) sans authentification, contrôle de quota applicatif, limitation de fréquence, ni plafond explicite de concurrence dans Express. Le seul plafond de corps JSON est 15 Mio. Le cache d’analyse évite seulement de recalculer une requête strictement identique sur la même instance ; il ne protège pas contre des requêtes uniques ni contre plusieurs instances serverless.

L’adaptateur Vercel expose toutes les routes Express via le catch-all. Aucun middleware de rate limiting ou vérification d’identité n’a été trouvé dans les fichiers du périmètre.

**Impact : élevé — une utilisation automatisée publique peut consommer le quota Gemini, déclencher des appels sortants et provoquer une indisponibilité pour les joueurs légitimes.** Les captures reçues peuvent également contenir des informations de compte et sont envoyées au service IA externe ; aucune authentification ne restreint l’accès au traitement.

**Correctif recommandé :**
- protéger les appels coûteux par une identité vérifiable (session serveur/JWT validé) ou un mécanisme anti-abus adapté au modèle d’accès de la PWA ;
- appliquer une limite distribuée par utilisateur et par IP au niveau d’un stockage partagé / middleware edge, avec plafonds journaliers et concurrence ;
- borner strictement les dimensions, le type MIME réel et la taille décodée des images avant appel Gemini ;
- ne pas considérer un compteur en mémoire de fonction serverless comme une protection globale ;
- ajouter des tests d’intégration couvrant accès anonyme, dépassement de quota, requêtes concurrentes et validation MIME.

**Pourquoi aucun patch local immédiat :** un rate limiter en mémoire dans Express ne serait pas fiable sur Vercel, où les instances serverless sont éphémères et multiples. Ajouter un simple secret statique côté navigateur ne protégerait pas l’API. Il faut choisir un mécanisme d’identité/stockage distribué compatible avec la configuration de déploiement et le flux d’accès actuel. Aucun service externe ni déploiement n’a été modifié.

## Défaut 2 — relais Web Share stocké uniquement en mémoire d’instance

**Constat confirmé dans le code examiné.**

`POST /api/share-target` dépose la capture dans la Map globale `sharedCaptureRelay`, puis redirige vers le navigateur avec un jeton. `GET /api/shared-capture/:token` recherche ce jeton dans la même Map et le supprime après lecture. L’adaptateur `api/[...path].ts` instancie l’application Express dans une fonction Vercel serverless.

Aucun stockage partagé ou persistant ne relie ces deux requêtes. En environnement serverless, la redirection et la récupération peuvent être traitées par deux instances différentes ; la seconde ne possède alors pas l’entrée mémoire de la première. Le comportement est également fragile après recyclage d’instance ou redémarrage du processus.

Le jeton est produit avec `Date.now()` et `Math.random()`, plutôt qu’avec un générateur cryptographiquement sûr. Comme il donne accès à une capture à usage unique, il doit être imprévisible et lié à une expiration.

**Impact : moyen à élevé — partage de capture non fiable sur Vercel et exposition potentielle si le jeton est deviné ou divulgué.**

**Correctif recommandé :** stocker temporairement la capture dans un stockage partagé avec TTL (objet privé ou KV), générer un jeton cryptographiquement aléatoire, ne permettre qu’une récupération à usage unique et supprimer l’objet après récupération/expiration. Ajouter tests multi-instance simulés, expiration, rejeu et jeton invalide.

**Pourquoi aucun patch local immédiat :** le choix du stockage et de ses permissions dépend de l’infrastructure de déploiement et ne peut pas être remplacé proprement par une Map ou un fallback local. Aucun fichier partagé, capture ni donnée de production n’a été écrit.

## Contrôles complémentaires

- `express.json` et le parser multipart limitent le corps à 15 Mio ; cela réduit les corps massifs mais ne remplace ni la validation de contenu ni les quotas d’appels.
- Le cache d’analyse est limité à 100 entrées et six heures, mais il est local à chaque processus.
- `/api/shared-capture/:token` consomme l’entrée après une lecture réussie dans l’instance qui la détient.
- La route catch-all Vercel importe `createApp(false)`, donc le relais mémoire est bien exécuté dans le contexte de la fonction serverless.
- Le contrôle porte sur le code et la configuration du dépôt ; aucun déploiement ni test réseau réel n’a été exécuté.

## Décision du lot

- Deux défauts d’architecture documentés ; aucun patch code appliqué, car les corrections exigent un contrôle d’abus distribué et un stockage partagé TTL.
- Tests globaux, lint, build et APK non lancés conformément à la consigne de les différer jusqu’à la fin de tous les lots.
- Aucun changement Supabase, stockage distant ou production.
- Dépôt GitHub 1 non consulté et non modifié.
