# Groupe 6313–6352 — audit de récupération des routines PWA

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`

## Périmètre

Audit de la récupération et de la persistance des minuteurs/routines hors ligne de la PWA :
- `src/components/OfflineRoutineView.tsx`

## Défaut confirmé — une seule entrée invalide peut effacer toutes les routines personnalisées

`loadRoutineTasks()` parse le tableau stocké puis vérifie seulement que la racine est un tableau non vide. Il appelle ensuite `parsed.map((t) => ...)` et accède directement à `t.enabled`, `t.endsAtMs`, etc. sans valider chaque élément.

Si une seule entrée est `null` ou n'est pas un objet valide, l'accès à ses propriétés déclenche une exception. Le `catch` retourne alors l'ensemble de `DEFAULT_TASKS`, abandonnant aussi toutes les entrées personnalisées valides du tableau.

Au montage, l'effet de persistance écrit ensuite l'état `tasks` dans `localStorage`. Les valeurs par défaut peuvent donc remplacer le tableau original : une seule entrée corrompue provoque la perte des routines personnalisées restantes.

## Correctif recommandé

- Valider les éléments individuellement avant toute lecture de propriété.
- Conserver les entrées valides et isoler les entrées invalides dans une quarantaine ou un journal de diagnostic.
- Ne pas persister automatiquement les valeurs par défaut tant que la récupération d'un stockage invalide n'a pas été explicitement décidée.
- Ajouter des tests : tableau contenant une entrée `null`, objet incomplet, champ numérique invalide, et tableau mixte valide/invalide ; vérifier que les routines valides ne sont pas écrasées.

Aucun patch appliqué : il faut définir une stratégie de quarantaine et de récupération qui préserve les données utilisateur.

## Autres observations

- Le journal Gorilla est conservé dans une clé locale distincte et limite les essais à 100 à l'enregistrement.
- Le ratio Gorilla est contrôlé à 100 % et les dégâts doivent être finis et positifs avant enregistrement.
- La file de captures est traitée séquentiellement avec un verrou de traitement via ref ; aucune correction supplémentaire n'a été appliquée sur les extraits examinés.

## Vérifications et limites

- Défaut établi par le chemin parse -> exception -> retour aux valeurs par défaut -> effet d'écriture.
- Aucun test, lint, build, APK ou workflow Actions exécuté.
- Aucun changement Supabase, SQL, RLS ou données de production.
- GitHub 1 non utilisé.
