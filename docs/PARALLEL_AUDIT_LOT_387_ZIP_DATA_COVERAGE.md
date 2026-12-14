# Lot 387 — Inventaire réel des données incluses dans le ZIP téléphone → tablette

Date : 14 décembre 2026  
Branche : `android/rebuild-from-main`  
Révision auditée : `676149410e8ac9d58aa73c955b5042b762d48a80`

## Vérification de la structure exportée

Le ZIP contient un manifeste, un payload `profiles.json` et les images référencées par les analyses. Le payload contient :
- tous les profils enregistrés, avec leur identifiant, nom et langue ;
- héros, compétences, robots, compétences de robots, ressources et puissance ;
- bâtiments et laboratoire Forticlad ;
- analyses/captures, champs incertains et références aux images ;
- historique Gorilla par profil et journal global ;
- événements, objectifs de profil, cases de préparation SvS ;
- espace Alliance par profil (serveur, nom, profil propre, membres), rangs et identifiant d'alliance du profil ;
- données Coach par profil, après migration des anciens DataStore/SharedPreferences/inventaires Forticlad ;
- routines hors ligne et données historiques compatibles (dont l'ancien espace Alliance) ;
- objectifs et cases SvS historiques stockés dans les préférences locales prises en charge.

Les images référencées sont exportées dans le ZIP sous noms SHA-256, puis réassociées à des fichiers locaux lors de l'import. Les captures non référencées ne sont pas ajoutées au ZIP.

## Contrôle des tests présents (lecture du code, non exécutés)

Le test `exportAndImportRestoresAllProfilesAndImageAndPreservesLocalSecret` construit deux profils et vérifie le retour des données principales : héros, robots, ressources, puissance, Forticlad, Alliance, événements, SvS, objectifs, captures/images, historique Gorilla et routines. Il vérifie également que les secrets locaux ne sont pas exportés et que le secret local de la tablette reste en place.

Autres scénarios présents :
- transfert du Coach depuis l'ancien DataStore et depuis les anciennes SharedPreferences ;
- absence de données Coach source : empêche la réapparition d'un ancien Coach de la tablette ;
- restauration de routines personnalisées et en pause ;
- effacement des anciennes données Alliance/routines/progression de destination quand la source n'en contient pas ;
- profils anciens sans champ Alliance : décodage avec valeurs par défaut ;
- rejet des archives tronquées, trop grandes, mal formées ou dont les images/checksums ne correspondent pas ;
- rollback et conservation des images en cas d'échec de commit.

## Points de vigilance confirmés

1. **Les paramètres généraux de l'application ne sont pas clonés** : préférences d'interface/appareil, authentification et secrets restent sur la tablette. La langue du profil, elle, est incluse dans chaque profil.
2. **Les données historiques ne sont pas toutes arbitrairement copiées** : seules les préférences historiques explicitement compatibles sont retenues ; les clés sensibles et les éléments en quarantaine bloquent l'export.
3. **Images** : seules les images effectivement référencées dans les analyses sont transférées. Un fichier d'image non référencé ne sera pas restauré, par conception.
4. **Alliance** : le workspace embarqué dans chaque profil est transféré. L'accès distant à l'alliance, les invitations, les rôles confirmés côté serveur et les notifications FCM ne sont pas des données locales de ZIP ; ils doivent se resynchroniser après reconnexion et restent soumis au serveur.
5. **Coach** : les données par profil sont migrées avant la prise du snapshot. Les sources historiques sont conservées sur le téléphone pendant cette migration.

## Conclusion

La structure actuelle du ZIP couvre les données de joueur et de progression attendues ; le test d'intégration source vérifie une large partie du parcours, mais il n'a pas été exécuté dans cet audit. Aucun champ manquant certain n'a été démontré dans le modèle `SavedPlayerProfile` ou le payload du ZIP.

**Ce qui n'est pas prouvé :** l'exhaustivité réelle du téléphone de l'utilisateur, l'accès effectif à chaque URI d'image, les volumes réels, la compatibilité entre versions installées, le bon rattachement du compte Alliance distant et la restauration sur la tablette physique. Seul un transfert réel sur appareils de test peut valider ces points.

## État d'exécution

- Audit du schéma et des chemins export/import : effectué.
- Tests existants : lus, non exécutés.
- Code applicatif modifié : non.
- Supabase, GitHub Actions, build et APK : non touchés.
- Données du téléphone : aucune opération destructive.
