# Lots 150–154 — transfert, sauvegarde, Coach et validation des données

Branche : `android/rebuild-from-main`  
Base contrôlée : `b7b0791ed6117d5c2e159b56c4529a5dc650d29b`  
Méthode : lecture statique ciblée des sources et tests existants. Aucun test, build, workflow Actions, APK ou changement Supabase exécuté.

## Lot 150 — export ZIP : amplification mémoire

- **FAIT / AUDITÉ** : `PlayerProfileBackupArchive.exportToUriLocked` conserve les images sous forme de `ByteArray` dans `imageBytes`, sérialise ensuite le payload complet en un autre `ByteArray` (limite 16 Mio), puis construit une map `entries` et un ZIP temporaire.
- **GARDE-FOUS EXISTANTS** : 32 Mio par image, 1 000 images, 160 Mio d'archive, manifeste 1 Mio, profils 100 ; SHA-256 et relecture de l'archive écrite avant validation.
- **RISQUE RÉSIDUEL** : la limite de 160 Mio porte sur l'archive et ne garantit pas que le pic RAM reste inférieur à 160 Mio. Les images décompressées, le JSON et les buffers ZIP coexistent. Sur un téléphone à mémoire limitée, un export volumineux peut échouer par manque de mémoire sans que les données source soient perdues.
- **À FAIRE** : exporter les entrées ZIP en streaming depuis les fichiers/captures, calculer les empreintes en flux, et conserver une validation complète avant publication SAF. Ne pas réduire les limites arbitrairement : mesurer le pic mémoire sur appareils réels.

## Lot 151 — import ZIP : staging disque correct, contenu décompressé en RAM

- **FAIT / AUDITÉ** : l'import borne les octets physiques à 160 Mio, stage le ZIP dans le cache privé, vérifie le répertoire central avec `ZipFile`, compare les entrées locales et centrales, refuse les chemins/entrées inattendus, contrôle chaque taille et le SHA-256.
- **RISQUE RÉSIDUEL** : `readArchive` place ensuite chaque entrée décompressée dans un `ByteArrayOutputStream`, puis dans une map `Map<String, ByteArray>`. Le plafond agrégé est 160 Mio ; les images sont donc toutes conservées en mémoire avant leur écriture individuelle sur disque.
- **FAIT / GARDE-FOU RESTAURATION** : les images sont écrites en fichiers temporaires, synchronisées, vérifiées puis renommées avant le commit des profils. En cas d'échec du commit et du rollback, les fichiers restaurés sont conservés par sécurité.
- **À FAIRE** : valider le manifeste et les checksums en flux, décompresser les images une par une dans un répertoire de staging privé, puis ne publier les références de profil qu'après validation intégrale. Ajouter des tests d'interruption à chaque frontière de staging/rename/commit/rollback. Aucun nettoyage agressif de ces fichiers ne doit être ajouté.

## Lot 152 — différence de couverture entre ZIP local et sauvegarde cloud

- **FAIT / CONFIRMÉ** : le ZIP transporte les routines (`routine_items_v1` et l'ancien état `offline_routine`), les profils, la progression Coach, les objectifs SvS, les journaux et les images d'analyse référencées.
- **FAIT / CONFIRMÉ** : l'enveloppe cloud `CloudGameAccountProfilePayload` ne contient que `SavedPlayerProfile` et `ProgressionPlayerProfile`. L'état des routines, stocké séparément dans SharedPreferences, n'y figure pas.
- **CONSÉQUENCE** : une restauration cloud seule ne restitue pas les minuteries/routines du téléphone. Le ZIP reste le parcours complet pour transférer cet état.
- **À FAIRE** : soit ajouter une sauvegarde cloud des routines versionnée, liée au propriétaire et au profil, avec validation/rollback et tests de changement de compte ; soit afficher clairement dans l'interface cloud que les routines nécessitent un ZIP. Ne pas fusionner silencieusement les routines de deux appareils.

## Lot 153 — catalogue de progression : couverture et provenance

- **FAIT / CONFIRMÉ** : les coûts communautaires sont étiquetés `COMMUNITY_REFERENCE`, associés à une URL et une date de contrôle. Les tests vérifient explicitement des catalogues partiels : par exemple certaines constructions ne couvrent que les niveaux 2–6, Gate 2–7, Inventory 2–7, Laundry 2–7, Playground 2–6 et Shower Room 2–10. Le laboratoire et le bureau du directeur disposent de plages plus longues.
- **GARDE-FOU** : les lignes publiées ne sont pas promues en coûts vérifiés en jeu ; les niveaux non publiés ne doivent pas être extrapolés.
- **RISQUE D'INTERPRÉTATION** : `dataComplete=true` signifie que la ligne/étape contient les données connues, pas que le catalogue couvre tous les niveaux du bâtiment. Les écrans doivent conserver cette distinction et annoncer les plages réellement disponibles.
- **À FAIRE** : exposer explicitement la couverture min/max et le statut « données communautaires à confirmer en jeu » pour chaque bâtiment ; ajouter un test de non-extrapolation au-delà du dernier niveau publié. La date de source actuelle est le 25/11/2026 : programmer une nouvelle vérification des sources avant de présenter ces valeurs comme actuelles.

## Lot 154 — bornes Forticlad du profil Coach cloud

- **FAIT / AUDITÉ** : `CloudProfilePayloadValidator.validateProgression` vérifie que les champs Forticlad sont non négatifs et que les collections/horodatages ont des limites.
- **ÉCART À CORRIGER** : contrairement au validateur du profil joueur qui borne le Forticlad à 0–10, la progression Coach cloud ne borne pas `forticladCurrentLevel`, `forticladTargetLevel` ni `forticladCompletedStages` à leurs plages métier. Une valeur positive aberrante peut donc passer cette validation structurelle.
- **À FAIRE** : définir une règle métier commune et explicite pour niveau 0–10, cible cohérente avec le niveau, et étapes 0–4 (ou règle documentée propre à ce modèle) ; rejeter les valeurs impossibles avant restauration sans les normaliser silencieusement. Ajouter tests de limites, valeurs extrêmes et profil legacy.
- **NON MODIFIÉ** : aucune donnée de profil n'a été normalisée ou réécrite pendant cet audit.

## Bilan opérationnel

- **FAIT / AUDITÉ** : cinq lots 150–154 documentés ; protections d'intégrité ZIP confirmées ; écart de couverture cloud des routines et absence de bornes Forticlad Coach identifiés.
- **À FAIRE PRIORITAIRE** : lots 150–152 (transfert fiable et mémoire), puis 154 (validation des données), puis 153 (transparence du Coach).
- **NON EXÉCUTÉS** : tous les tests, compilation, workflow Actions et APK. Le chantier K (validation finale) et le chantier N (APK final) restent réservés.
- **AUCUNE ACTION DESTRUCTIVE** : aucun profil, archive, capture, compte, membre, secret, token, routine, progression ou donnée Supabase n'a été supprimé ou modifié.
