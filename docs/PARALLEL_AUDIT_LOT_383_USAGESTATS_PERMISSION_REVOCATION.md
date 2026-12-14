# Lot 383 — Révocation de l'accès Usage Stats pendant la surveillance

## Défaut confirmé

Le détecteur vérifiait l'autorisation Usage Access avant d'interroger `UsageStatsManager.queryEvents`. Cette autorisation peut être retirée dans les paramètres Android entre les deux opérations. Dans ce cas, Android peut lever `SecurityException`, qui n'était pas interceptée : une simple révocation par l'utilisateur pouvait donc interrompre le chemin de surveillance.

Un second cas était incomplet : si l'autorisation était déjà absente au début de l'appel, le détecteur retournait `null` mais conservait son ancien curseur et son ancien état de premier plan. Après réautorisation, la requête incrémentale pouvait ne relire qu'une courte fenêtre et manquer des transitions survenues pendant l'interruption.

## Correction

- La vérification AppOps traite désormais `SecurityException` comme une autorisation indisponible.
- Quand Usage Access est absent, l'état de premier plan et le curseur temporel sont réinitialisés.
- La requête `queryEvents` est protégée contre une révocation intervenue après la vérification.
- En cas de révocation pendant la requête, le résultat devient indisponible sans faire remonter l'exception et l'état est réinitialisé pour repartir d'un historique frais après réautorisation.
- Les erreurs fatales de VM ou de linkage ne sont pas interceptées par cette protection.

## Tests ajoutés, non exécutés

- La fonction de requête sécurisée retourne `null` si la requête lève `SecurityException`.
- Une requête réussie conserve son résultat.
- Les tests existants du curseur temporel et des transitions restent en place.

## Limites / validation

La révocation réelle dans les paramètres Android, puis la réautorisation et la reprise de surveillance, restent à valider sur appareil dans le lot K. Aucun test Gradle, lint, build, workflow Actions ou APK n'a été lancé. Aucun changement Supabase.