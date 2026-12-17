# Groupe 5673–5712 — provenance des dates des guides de secours Coach IA

## Périmètre
- `data/GeminiAssistantRepository.kt`
- Chemin de secours `fetchDirectInternetGuides`, collecte des pages LojWiki et conversion en `GroundedWebSource`.

## Défaut constaté
Les pages LojWiki étaient ajoutées comme sources avec `dateStr = todayDate`, où `todayDate` correspondait à la date d'exécution de la recherche. Aucune date de publication ou de mise à jour n'était extraite de ces pages. La date de consultation était donc présentée comme une date de source, ce qui pouvait faire croire qu'une fiche ancienne avait été publiée le jour même.

## Correctif
- Suppression de la date artificielle calculée au moment de la recherche.
- Les sources LojWiki sans date explicitement fournie sont désormais enregistrées avec `dateStr = null`.
- Les dates réellement extraites des réponses WordPress LojXLab restent inchangées.
- Aucun changement aux URLs, contenus, recommandations, ou garde-fous du mode fallback.

## Vérification
- Readback du fichier après commit : effectué.
- Contrôle statique : l'ancien `todayDate` n'est plus utilisé dans le chemin LojWiki et `dateStr = null` est appliqué.
- Aucun test spécifique du dépôt réseau Gemini n'a été trouvé dans les chemins de tests examinés ; aucun test global n'a été lancé.

## Git et exécution
- Dépôt : `macmaxpayne7700-sketch/-Loj-3`
- Branche : `android/rebuild-from-main`
- Commit correctif : `6f112e062724c8cf5f6043b19686e6c2ddb62000`
- Aucun test, lint, compilation, build, APK ou workflow Actions lancé (conformément à la consigne d'attendre la fin des lots).
- Aucun changement Supabase ou production.
