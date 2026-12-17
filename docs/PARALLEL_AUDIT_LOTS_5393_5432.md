# Groupe 5393–5432 — audit des notifications push d’alliance

## Périmètre inspecté
- `FcmMessagingService.kt` : résolution de la langue du profil actif, fallback des libellés, permission, identité du destinataire et construction de la notification.
- `AlliancePushVisibility.kt` et ses tests : filtrage après déconnexion/changement de compte.
- `FcmMessagingServiceTest.kt` : couverture des langues, profils absents/invalides et erreurs fatales.
- `MainActivity.kt` et `AllianceNotificationNavigationTest.kt` : prise en charge des intents de notification.
- `SupabaseAuthRepository.kt`, `send-alliance-push/index.ts` et migration des jetons : enregistrement, suppression et validation des destinataires.

## Défaut confirmé et corrigé
Le fallback FCM couvrait FR (par défaut), EN, DE, TR, RU et ZH, mais pas IT, JA et KO. Les profils dont `languageCode` valait `it`, `ja` ou `ko` recevaient donc les titres, noms de canal et textes français.

Correctif appliqué dans `FcmMessagingService.kt` :
- ajout des libellés italiens ;
- ajout des libellés japonais ;
- ajout des libellés coréens.

Le comportement français par défaut est conservé pour les profils absents, invalides ou les codes non pris en charge.

## Tests ajoutés / ajustés
Dans `FcmMessagingServiceTest.kt` :
- le tableau de vérification des langues couvre désormais les neuf codes FR/EN/DE/TR/RU/ZH/IT/JA/KO ;
- le cas de fallback français utilise désormais un code non pris en charge (`es`) au lieu de l’italien ;
- les cas profil absent, JSON invalide, profil actif introuvable et préférences trop volumineuses restent couverts.

## Contrôles complémentaires
- Les notifications ne transportent pas le texte de l’annonce ; le contenu reste à récupérer dans l’inbox protégée par RLS.
- Le client vérifie permission, session active, identité du destinataire et présence d’un identifiant avant d’afficher une notification.
- L’enregistrement et la suppression du jeton sont sérialisés par le mutex process-wide du dépôt.
- Aucun correctif supplémentaire n’a été appliqué aux autres chemins : pas de défaut démontré nécessitant une modification sûre dans ce lot.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/service/FcmMessagingService.kt`
- `android/app/src/test/java/com/landsofjail/assistant/service/FcmMessagingServiceTest.kt`

## Vérification et limites
- Les deux fichiers modifiés ont été relus sur la branche après écriture ; les traductions IT/JA/KO et les cas de test correspondants sont présents.
- Tests, lint, compilation, build, APK et GitHub Actions : **non exécutés**, conformément à la consigne de terminer tous les lots avant la campagne globale.
- Aucune migration, requête d’écriture Supabase ou modification de données de production effectuée.
- Dépôt de travail : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`.
- Le dépôt GitHub 1 `Macfly125/Land-of-jail-assistante-` n’a pas été modifié.
