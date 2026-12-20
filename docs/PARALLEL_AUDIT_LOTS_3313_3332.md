# Groupe 3313–3332 — bornage des valeurs mises en quarantaine des captures

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Constat
`CaptureInboxQuarantine.preserveAndRemove()` convertissait toute valeur de préférence inattendue avec `toString()` avant d'appliquer la limite de taille du journal. Or SharedPreferences peut contenir un `Set<String>` ; sa conversion parcourt tous les éléments et construit une représentation complète avant le contrôle de taille. Une valeur anormalement volumineuse pouvait donc provoquer une allocation importante précisément pendant la récupération d'une boîte de captures corrompue.

## Correctif
- Les valeurs prises en charge pour la quarantaine sont désormais les types scalaires de SharedPreferences : String, Int, Long, Float et Boolean.
- Les types non pris en charge, notamment Set<String>, sont refusés avant toute conversion.
- En cas de refus, la méthode ne modifie ni la valeur source ni le journal de récupération.
- Le contrôle de taille JSON, la limite de 512 entrées et le commit atomique source/journal restent inchangés.

## Test de non-régression ajouté (non exécuté)
- Injecte un Set<String> volumineux dans la clé source.
- Vérifie que la quarantaine échoue proprement, que le Set reste présent et que le journal existant est strictement conservé.

## Commits
- Code : `09e917dedfeeaef2ac25c10acd28cc48312f13de`
- Test : `5d56551825bb74ef28fa76bb8fce022284521a9c`

## État
- Correctif et test enregistrés sur `android/rebuild-from-main`.
- Test ajouté mais non exécuté.
- Aucun test global, build, compilation, lint, APK ou workflow GitHub Actions lancé.
- Aucune donnée de capture, profil, compte, session, jeton ou donnée Supabase modifiée ou supprimée.
- `main` reste intacte.
