# Groupe 5593–5632 — audit traduction locale et catalogue de codes cadeaux

## Périmètre inspecté
- `data/OnDeviceIdeaTranslator.kt`
- `data/GiftCodeRepository.kt`
- `data/OnDeviceIdeaTranslatorTest.kt`
- `data/GiftCodeRepositoryTest.kt`

## Traduction locale ML Kit
- Les codes langue pris en charge sont convertis vers les identifiants canoniques ML Kit ; les alias chinois `zh` et `zh-CN` sont traités comme la même langue.
- Les codes inconnus sont refusés explicitement au lieu de choisir silencieusement une langue de remplacement.
- Une traduction dans la même langue retourne le texte source sans créer de client ML Kit.
- Le client Translator est fermé dans `finally`, après téléchargement éventuel du modèle et traduction.
- Les adaptateurs Task->coroutine vérifient que la continuation est toujours active avant de la reprendre.
- Les tests couvrent les mappings FR/IT/RU, la casse, les alias, la conservation de langue d'une réponse inchangée et le rejet d'une langue non prise en charge.
- Limite de couverture : aucun test d'intégration ML Kit ne vérifie téléchargement réel du modèle, panne réseau, fermeture pendant une opération ou annulation en vol. L'implémentation est néanmoins cohérente au niveau du cycle de vie observé ; aucun défaut concret démontré. Une annulation de coroutine ne constitue pas ici une garantie d'annulation de la tâche Google Play Services sous-jacente.

## Catalogue et récupération des codes cadeaux
- Les sources sont interrogées en parallèle sur Dispatchers.IO avec timeouts de connexion et lecture.
- Le lecteur UTF-8 borne le corps à 4 Mio et rejette un dépassement avant accumulation supplémentaire.
- Une erreur de source est isolée ; une source indisponible ne supprime pas les données précédemment connues.
- L'annulation coroutine et les erreurs JVM fatales sont explicitement propagées.
- L'extraction HTML privilégie les balises `code` et limite les autres candidats aux blocs de texte contextualisés par des titres/termes de codes cadeaux.
- Les dates d'expiration ne sont appliquées que si une date explicite et valide est trouvée ; une mention d'une section expirée sans date passe en revue plutôt que d'inventer une expiration.
- Les statuts communautaires ne sont pas promus en statut confirmé par simple répétition entre sites.
- Les tests couvrent limites de taille, exceptions, annulation, erreurs fatales, dates strictes, dates d'expiration, contexte des titres HTML, distinction des codes par casse et conservation des statuts.
- Aucun défaut de logique démontré sur les chemins examinés. Les sources restent communautaires : l'application ne prétend pas valider une récompense auprès du serveur du jeu.

## Décision
Aucun correctif de production n'est justifié par les éléments inspectés. Rapport d'audit uniquement.

## Vérifications différées
Conformément à la consigne de fin de chantier, aucun test, lint, build, compilation, APK ou GitHub Actions n'a été lancé. Les tests existants seront exécutés pendant la campagne globale finale.
Aucune modification Supabase, SQL, RLS ou production.

## Statut
- Audit et rapport : branche `android/rebuild-from-main`.
- Correctif de code : aucun.
- Branche `main` : non modifiée.
