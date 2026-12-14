# Lots 175–179 — transfert ZIP, routines et Coach de progression

Branche : `android/rebuild-from-main`
Audit statique des sources et inventaire des tests présents. Aucun test exécuté, aucun build, aucune Action GitHub, aucun APK, aucune modification de données.

## Lot 175 — mémoire et limites du transfert ZIP
- **FAIT / CONFIRMÉ** : limite physique ZIP 160 Mio, limite manifeste 1 Mio, profils 16 Mio, capture 32 Mio, 1 000 captures, 100 profils ; vérification SHA-256, entrées autorisées, chemins, doublons et répertoire central ZIP.
- **FAIT / CONFIRMÉ** : import copie d'abord le ZIP source dans un fichier temporaire privé borné, puis vérifie le répertoire central avant d'accepter les entrées. Les entrées ZIP sont rapprochées des sommes de contrôle du manifeste.
- **ÉCART / À FAIRE** : export et import conservent encore des tableaux d'octets et des collections d'entrées en mémoire (`ImageBytes`, `ByteArrayOutputStream`, map `entries`). Un transfert proche de 160 Mio peut provoquer une forte pression mémoire, surtout sur un téléphone ancien.
- **DÉCISION TECHNIQUE À PRÉPARER** : pipeline ZIP streaming vers fichiers de staging, validation complète du manifeste et de toutes les empreintes avant publication, puis commit des références. Ne pas remplacer le chemin actuel tant que les tests de corruption, reprise et rollback ne sont pas équivalents.

## Lot 176 — publication atomique des profils et captures
- **FAIT / CONFIRMÉ** : les captures restaurées sont écrites dans un fichier temporaire, synchronisées (`fd.sync`), vérifiées par SHA-256 puis renommées avant que les profils ne les référencent.
- **FAIT / CONFIRMÉ** : les préférences précédentes sont sauvegardées ; en cas d'échec du commit, le code tente un rollback. Si le rollback échoue, les nouvelles images sont conservées pour éviter de casser des profils qui auraient malgré tout été écrits.
- **FAIT / CONFIRMÉ** : nettoyage de démarrage prudent ; il s'abstient lorsque les profils sont illisibles et conserve les images référencées.
- **TESTS PRÉSENTS, NON EXÉCUTÉS** : échec après restauration d'image, capture préexistante vérifiée, mauvais type de marqueur au rollback, ZIP tronqué, central directory incohérent, traversal de chemin, image manquante, nettoyage en cas de préférences illisibles.
- **À FAIRE** : tests déterministes d'arrêt du processus à chaque frontière (après fsync, après rename, avant commit, après commit, pendant rollback) sur appareil réel.

## Lot 177 — routines et objectifs SvS dans l'archive
- **FAIT / CONFIRMÉ** : l'export inclut les routines modernes `routine_items_v1`, les anciennes préférences de routine et les objectifs/checklists SvS ; il produit des instantanés vides explicites afin de ne pas conserver les anciennes valeurs de la tablette cible.
- **FAIT / CONFIRMÉ** : l'import valide les champs des routines, leurs identifiants, durées et états de pause avant de modifier les préférences ; le rollback restaure les anciennes valeurs si le commit échoue.
- **FAIT / CONFIRMÉ** : si une archive ancienne ne possède que les préférences de routine historiques, l'import retire la routine moderne pour permettre la migration historique au démarrage.
- **TESTS PRÉSENTS, NON EXÉCUTÉS** : routine personnalisée en pause, absence de routines, absence d'objectifs SvS, durée/horodatage invalides, état de minuterie incohérent.
- **À FAIRE** : vérifier sur téléphone et tablette la reprise d'un timer en pause, le fuseau/horloge système modifiés, et l'absence de doublon après import répété.

## Lot 178 — progression Coach et migration multi-profils
- **FAIT / CONFIRMÉ** : le ZIP appelle la migration Coach pour chaque profil avant de figer son instantané ; le profil Coach cible est inclus dans l'archive.
- **FAIT / CONFIRMÉ** : même un profil sans ancien Coach reçoit un instantané vide et un marqueur de migration, afin d'empêcher la tablette de réinjecter son ancienne progression locale.
- **FAIT / CONFIRMÉ** : les sources historiques DataStore, SharedPreferences et inventaire Forticlad sont conservées ; les marqueurs sont écrits après le commit du profil cible.
- **TESTS PRÉSENTS, NON EXÉCUTÉS** : migration historique incluse dans ZIP, absence de données Coach, blocage de réimport des données historiques de la tablette, valeurs historiques corrompues conservées.
- **À FAIRE** : tests d'interruption réelle entre migration de plusieurs profils, puis export ; vérifier que la reprise ne mélange jamais progression du téléphone et progression de la tablette.

## Lot 179 — moteur de calcul de progression
- **FAIT / CONFIRMÉ** : le moteur ordonne les prérequis, détecte les cycles et dépendances absentes, exclut les coûts à confirmer, n'utilise que les stocks confirmés et signale les coûts/durées inconnus.
- **FAIT / CONFIRMÉ** : les alias de ressources sont normalisés ; les observations OCR incertaines n'écrasent pas les quantités confirmées ; les conflits au dernier horodatage rendent le stock inconnu.
- **FAIT / CONFIRMÉ** : les totaux de coûts et durées saturent à `Long.MAX_VALUE` au lieu de déborder.
- **TESTS PRÉSENTS, NON EXÉCUTÉS** : prérequis, cycles, données inconnues, stocks confirmés, alias FR/EN/RU/ZH/JA/KO, conflits OCR et saturation numérique.
- **ÉCART PRODUIT** : le moteur calcule un plan de progression générique ; il ne remplace pas encore le Coach tactique Cage/Tumulte et ses recommandations de héros/ratios par rôle. Garder deux moteurs et deux types de conseil distincts.

## Bilan
- **FAIT / AUDITÉ** : protections ZIP, publication/rollback, intégration routines/SvS, migration Coach et sûreté du calcul de progression.
- **À FAIRE** : streaming ZIP à faible mémoire ; tests d'interruption Android réels ; vérification horloge/timers téléphone-tablette ; recommandations tactiques Cage/Tumulte séparées du plan de progression.
- **AUDITÉ NON MODIFIÉ** : aucune source ni migration modifiée dans ces lots.
- **NON EXÉCUTÉ** : tous les tests listés, compilation, Actions, APK et test réel de transfert.
- Aucune donnée joueur, routine, progression, capture, sauvegarde ou session n'a été modifiée ou supprimée.
