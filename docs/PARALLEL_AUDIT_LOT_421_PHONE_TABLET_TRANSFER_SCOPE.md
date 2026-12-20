# Lot 421 — Périmètre réel du transfert téléphone → tablette

## Deux parcours distincts confirmés dans le code

### Synchronisation des profils cloud

Le bouton de synchronisation construit un instantané à partir de `player_profiles_v1` sous `BackupStorageCoordinator.withExclusive`, charge les données Coach propres à chaque profil, valide les identifiants/propriétaires et envoie un `CloudGameAccountProfilePayload` par profil.

Le modèle `SavedPlayerProfile` comprend notamment :
- analyses et références d'images (les URI d'image sont volontairement vidées avant l'envoi cloud) ;
- héros, robots, ressources et puissance ;
- progression Forticlad, laboratoires, gorilles et événements ;
- espace Alliance, identifiant Alliance, checklist SvS et objectifs.

Le payload cloud comprend le profil et les données de progression Coach. Il ne contient pas l'archive ZIP, les octets des images, les files locales de captures, ni les routines/minuteries Android.

### Archive ZIP privée

L'archive ZIP prend un périmètre plus large :
- tous les profils et le profil actif ;
- journaux de dégâts et données Coach par profil ;
- images d'analyses déjà enregistrées et référencées ;
- espace Alliance, identifiant Alliance, objectifs et checklist SvS via les profils/préférences prises en charge ;
- routines/minuteries Android, y compris les échéances et temps restants en pause ;
- préférences historiques prises en charge et nécessaires aux migrations.

Elle exclut les sessions/secrets d'authentification, les fichiers temporaires non référencés et les files de captures OCR encore en attente. L'export/import est bloqué si une file de capture est en attente, en erreur, en traitement, quarantainée ou mal formée.

## Point de sécurité pour l'installation tablette

La synchronisation cloud des profils et l'archive ZIP ne sont pas interchangeables. Pour un transfert le plus complet possible, le ZIP est le parcours adapté. Il faut conserver le téléphone source et son application intacte jusqu'à validation sur la tablette : présence de tous les profils, progression Coach, images, routines/minuteries, Alliance et données SvS.

## Validation encore requise

Aucun test réel téléphone → tablette n'a été exécuté dans ce lot. Il reste à vérifier sur appareils :
1. export depuis le téléphone et contrôle du SHA-256 ;
2. copie du ZIP vers la tablette sans altération ;
3. import tablette avec données préexistantes, puis comparaison des profils et images ;
4. ouverture de l'application et vérification manuelle de chaque rubrique ;
5. redémarrage de la tablette et vérification de la persistance.

Aucun test automatisé, build, GitHub Actions, APK ou changement Supabase dans ce lot.
