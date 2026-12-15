# Lots 588 à 592 — abstention sûre du nettoyage des captures

Branche : `android/rebuild-from-main`  
Base : `da8ece752c1abfd6321e085191a8deaf542e834a`

## Lot 588 — référence vers un fichier manquant

**TEST ÉCRIT — NON EXÉCUTÉ**

Ajout d'un test Robolectric : si une inbox persistée référence une capture qui n'existe plus, le nettoyage doit s'abstenir. Il ne peut pas déduire que les autres images anciennes sont supprimables alors que l'inventaire des références est incohérent.

## Lot 589 — référence en dehors du répertoire privé

**TEST ÉCRIT — NON EXÉCUTÉ**

Ajout d'un test Robolectric : si une inbox référence un fichier extérieur à `filesDir/captures`, le nettoyage s'abstient et conserve les fichiers candidats. Cela vérifie le garde-fou de confinement canonique.

## Lot 590 — comportement conservateur global

**AUDITÉ**

Le nettoyage suit une règle « tout ou rien » pour l'inventaire des références : corruption, quarantaine, URI non-file, chemin extérieur ou fichier référencé manquant interrompent la suppression. Les tests ajoutés aux lots 583–590 couvrent maintenant les cas principaux d'abstention et de conservation.

Commit tests : `6bdb7c0fa34f46abf537dcc3d31039533f32a07c`.

## Lot 591 — concurrence et verrouillage

**AUDITÉ**

L'appel de nettoyage dans `LandsOfJailApp` est exécuté sous `BackupStorageCoordinator.withExclusive`. Les mises à jour de la file d'analyse prennent le même verrou. Le contrôle de référence et la suppression ne sont donc pas séparés d'une modification concurrente de cette file par les chemins qui respectent ce coordinateur.

## Lot 592 — validation restante

**À FAIRE**

- Exécuter les tests Robolectric/unitaires lors de la campagne K.
- Tester sur appareil une capture en attente, une inbox endommagée, un redémarrage et un partage concurrent.
- Confirmer que le nettoyage ne supprime aucune capture encore récupérable.

## État d'exécution et sécurité

- Tests ajoutés mais **non exécutés** ; aucun lint/build/Actions/APK lancé.
- Quota Actions et lots K/N réservés.
- Aucune capture réelle, donnée joueur, archive cloud, clé, secret ou migration Supabase modifié.
- `main` intacte.
