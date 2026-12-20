# Lots 448 à 452 — intégrité des profils, Coach, routines et progression lors du transfert

Branche : `android/rebuild-from-main`.
Audit statique du code et des tests existants. Aucun test, build, lint, workflow GitHub Actions, APK ou appel Supabase exécuté.

## Lot 448 — cohérence du snapshot multi-profils

**Protections présentes.**
- L'export lit les préférences complètes dans une seule map snapshot ; les profils et le profil actif ne sont pas relus séparément au fil de l'encodage.
- Les identifiants de profils sont contrôlés, le nombre maximal est borné, et l'identifiant actif doit correspondre à un profil exporté.
- Les profils sont fingerprintés dans le manifeste et les octets de l'archive sont relus/vérifiés après écriture SAF.
- Le test `onePreferencesMapSnapshotDoesNotMixAtomicProfileWrites` couvre le risque de mélange de générations SharedPreferences.
- Le test `exportAndImportRestoresAllProfilesAndImageAndPreservesLocalSecret` couvre le transfert de plusieurs profils et la conservation d'un secret local destination.

**À faire :** tests instrumentés d'arrêt du processus pendant l'export et de changement de profil sur appareil.

## Lot 449 — migration du Coach par profil

**Protections présentes.**
- Le Coach utilise une clé cible par identifiant de profil.
- La migration valide les types et l'identité du profil ; les valeurs historiques mal formées arrêtent l'opération au lieu d'être converties en zéro.
- Le marqueur de migration et le profil cible sont validés dans le même commit SharedPreferences.
- Les sources DataStore et SharedPreferences historiques sont conservées ; elles ne sont pas supprimées après migration.
- Pendant l'export, chaque profil passe par `loadForBackup`, y compris un snapshot vide pour empêcher la tablette de réintroduire un ancien Coach local.
- Les tests existants couvrent la migration SharedPreferences, DataStore et l'absence de données Coach côté source.

**À faire :** tests de crash/reprise entre lecture de la source, commit cible et création du ZIP ; vérifier sur appareil que deux profils alternés ne partagent jamais leurs stocks.

## Lot 450 — routines et minuteries

**Protections présentes.**
- Le ZIP inclut les routines modernes et les préférences historiques nécessaires à la migration.
- Un snapshot moderne vide est distinct d'une ancienne archive qui doit encore passer par la migration legacy.
- L'import d'une archive sans routines remet l'état destination à vide au lieu de conserver silencieusement le planning de la tablette.
- Les identifiants sont limités à la liste prise en charge ; doublons, durées invalides, horodatages incohérents et états incompatibles sont rejetés.
- Les tests couvrent les minuteries personnalisées en pause, les routines absentes, les données legacy mal formées et les états de timer incohérents.

**À faire :** test sur appareil du changement de profil pendant une minuterie et du redémarrage après import avec minuterie en pause.

## Lot 451 — objectifs SvS et stocks de progression

**Protections présentes.**
- Les préférences locales de progression et les cases SvS sont intégrées au snapshot ZIP.
- L'absence de valeurs historiques dans la sauvegarde doit effacer les valeurs destination correspondantes ; elle ne doit pas fusionner les objectifs du téléphone et de la tablette.
- Les clés de Coach propres à chaque profil sont exclues de ce snapshot générique et transférées par le codec Coach dédié.
- Les conversions numériques refusent fractions, négatifs, dépassements et valeurs Float historiques potentiellement arrondies.
- Les tests couvrent l'effacement des anciennes valeurs destination, les bornes numériques et les stocks Forticlad historiques.

**À faire :** valider avec les données réelles anonymisées du téléphone que les objectifs et stocks attendus sont présents avant le transfert final.

## Lot 452 — remplacement atomique et retour arrière

**Protections présentes.**
- L'import valide l'archive, les images, les références et les métadonnées avant de remplacer les préférences de profils.
- Le snapshot destination est capturé une fois, avec les types SharedPreferences originaux.
- Le commit remplace les profils, le profil actif, les routines, les préférences de progression et les marqueurs de migration.
- Si le commit échoue, un retour arrière restaure les valeurs précédentes. Si le rollback échoue également, les nouvelles images sont conservées pour éviter de casser des profils potentiellement déjà persistés.
- Les tests existants couvrent les types inattendus, les marqueurs mal formés, les clés Coach importées, les images et plusieurs cas de rollback.

**À faire :** provoquer les deux scénarios d'échec de commit sur appareil ou via un point d'injection test dédié ; vérifier ensuite le redémarrage et la cohérence des références d'images.

## Tableau de suivi

| Domaine | Statut |
|---|---|
| Snapshot multi-profils | Code + tests existants ; tests appareil à faire |
| Migration Coach par profil | Code + tests existants ; crash tests à faire |
| Routines / minuteries | Code + tests existants ; tests appareil à faire |
| Objectifs SvS / stocks | Code + tests existants ; comparaison réelle à faire |
| Import / rollback | Code + tests existants ; fault injection à faire |
| Transfert complet téléphone → tablette | Non validé sur les deux appareils |

Aucune correction applicative n'a été nécessaire sur les chemins examinés : les garde-fous et tests unitaires correspondants sont déjà présents dans la branche. Les tests existants n'ont pas été exécutés. Aucune donnée locale, capture, archive, compte, secret ou donnée Supabase n'a été modifiée. `main` reste intacte. Les validations finales restent réservées aux lots K et N.
