# Lots 85–89 — mémoire ZIP, restauration et notifications

Branche : `android/rebuild-from-main`.
Périmètre : lecture statique du code courant. Aucun build, test, workflow Actions, APK ou déploiement lancé.

## Lot 85 — mémoire de l'export ZIP
- **AUDITÉ / RISQUE CONFIRMÉ** : `exportToUriLocked` conserve les images uniques dans `linkedMapOf<String, ImageBytes>`, puis construit une seconde map `entries` contenant les ByteArray de toutes les entrées ZIP.
- **FAIT / GARDE-FOU EXISTANT** : limites de 1 000 images, 32 Mio par entrée, 160 Mio pour l'archive, manifeste limité à 1 Mio, SHA-256 par entrée et vérification SHA-256 de l'archive relue après écriture.
- **CONSÉQUENCE** : plusieurs représentations des mêmes données coexistent (images, payload JSON, map des entrées, archive temporaire). Le pic mémoire peut être nettement supérieur à la taille ZIP finale.
- **À FAIRE** : export ZIP en flux vers un fichier de staging, une entrée à la fois ; calcul du digest pendant l'écriture ; conserver la vérification finale de l'archive et le staging atomique avant destination SAF.

## Lot 86 — mémoire de l'import ZIP
- **AUDITÉ / RISQUE CONFIRMÉ** : `importFromInputLocked` appelle `readArchive` et récupère une map d'entrées en ByteArray ; chaque image est ensuite relue depuis cette map, contrôlée, puis écrite sur disque.
- **FAIT / GARDE-FOU EXISTANT** : manifeste strict, égalité entre entrées ZIP et checksums déclarés, validation SHA-256, noms d'images hexadécimaux, limites d'entrées et nombre d'images.
- **À FAIRE** : extraire les entrées vers un dossier temporaire privé, contrôler tailles et SHA-256 en streaming, valider l'ensemble du manifeste avant publication des profils. Toute erreur doit supprimer uniquement les fichiers temporaires créés par cette importation.

## Lot 87 — publication et récupération des images restaurées
- **FAIT / CODE EXISTANT** : images écrites dans des fichiers temporaires, synchronisées avec `fd.sync()`, recontrôlées par SHA-256 puis renommées avant le commit des références profils.
- **FAIT / CODE EXISTANT** : les nouveaux fichiers sont conservés si le commit des profils et le rollback échouent tous deux ; le nettoyage au démarrage recalcule les références et s'abstient si le JSON profils ne peut pas être décodé.
- **À FAIRE** : tests de coupure de processus et de panne disque aux frontières staging → renommage → commit → rollback → nettoyage. Ne pas modifier le nettoyage sans ces preuves.

## Lot 88 — rollback des préférences
- **FAIT / CODE EXISTANT** : snapshot des préférences précédentes avant remplacement ; tentative de restauration des valeurs si `commit()` échoue ; préservation des images si l'état durable devient incertain.
- **POINT À VÉRIFIER** : le rollback restaure les champs explicitement suivis et les groupes conditionnels ; test de matrice nécessaire pour chaque clé facultative et chaque combinaison de données historiques.
- **À FAIRE** : tests déterministes d'échec commit/rollback, notamment quand les snapshots contiennent des types inattendus. Aucun changement de données effectué.

## Lot 89 — visibilité des notifications Alliance
- **FAIT / CODE EXISTANT** : `shouldDisplayAlliancePush` n'autorise l'affichage que si permission présente, compte actif non vide, destinataire non vide, identifiants égaux et message identifié.
- **LIMITE DE CET AUDIT** : ce helper ne prouve pas à lui seul que le payload FCM ne transporte jamais de titre ou corps sensibles, ni que toutes les entrées de notification l'utilisent.
- **À FAIRE** : suivre le chemin complet serveur → payload FCM → service Android → notification locale et vérifier le comportement après déconnexion/changement de compte.

## Bilan
- **AUDITÉ NON MODIFIÉ** : lots 85–89.
- **FAIT / CONFIRMÉ PAR LECTURE** : les contrôles de taille, empreintes, staging et rollback existent ; le risque de pic mémoire export/import est confirmé par les structures ByteArray simultanées.
- **À FAIRE** : refactor streaming et tests de panne réservés à une série dédiée avant K (validation finale).
- Aucun profil, archive, capture, compte, secret ou token modifié/supprimé.
