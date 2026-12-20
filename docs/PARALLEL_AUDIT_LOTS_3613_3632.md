# Audit parallèle — lots 3613–3632

## Périmètre
Relecture ciblée de la frontière de persistance du Coach :
- `ProgressionProfileCodec.decodeOrNull`
- `ProgressionProfileMigration`
- `parseLegacyInventoryStockValue`
- tests de migration historique et de restauration ZIP.

## Contrôles effectués
- Refus des versions de schéma présentes mais mal formées ; seules les versions prises en charge sont acceptées.
- Vérification de l'association entre le profil décodé et le `profileId` demandé.
- Conservation des sources historiques si le JSON est invalide, vide, associé à un autre profil ou contient un type inattendu.
- Validation stricte des marqueurs de migration et du stock Forticlad historique.
- Refus des valeurs Float non finies, négatives, fractionnaires ou au-delà de la zone où la précision entière est garantie.
- Vérification du blocage de fusion des anciennes données locales après restauration ZIP.
- Les erreurs fatales JVM sont relancées au lieu d'être converties en profil absent.

## Résultat
Aucun défaut supplémentaire suffisamment établi pour justifier une modification du code dans ce périmètre. Les protections existantes sont déjà explicites et plusieurs scénarios de non-régression sont couverts par des tests source.

Ce groupe est donc un audit de sécurité/persistance, pas un correctif applicatif. Aucun fichier de données utilisateur ou store historique n'a été manipulé.

## Limites restantes
Les tests Robolectric et les parcours réels de migration/restauration restent à exécuter lors de la campagne finale. L'audit statique ne démontre pas le comportement sur appareil après arrêt forcé, manque d'espace ou interruption pendant l'écriture.

## Validation différée
Aucun test, compilation, lint, build, APK ou workflow Actions lancé. Aucune donnée utilisateur, profil, compte, capture ou donnée Supabase modifiée ou supprimée. `main` et les branches historiques restent intactes.
