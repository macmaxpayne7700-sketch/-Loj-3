# Lot 425 — transaction d'import ZIP et cohérence téléphone → tablette

## Périmètre

Audit statique du chemin d'import ZIP local et cloud sur `android/rebuild-from-main`.
Aucune donnée utilisateur, aucun compte Supabase et aucun appareil n'ont été modifiés.

## Protections confirmées dans le code

- `BackupStorageCoordinator.withExclusive` sérialise l'import, l'export, les sauvegardes locales et les opérations de nettoyage concernées.
- L'import invalide les générations d'autosauvegarde avant et après la transaction. L'import cloud refait également le contrôle des captures en attente sous verrou, juste avant la lecture de l'archive.
- Le ZIP est d'abord copié dans un fichier temporaire privé avec une limite physique. Le répertoire central ZIP et les en-têtes locaux doivent décrire exactement les mêmes entrées.
- Les noms, types, quantités, tailles et sommes SHA-256 des entrées sont vérifiés avant publication des profils.
- Les images sont préparées dans des fichiers temporaires, synchronisées sur disque, re-hachées, puis renommées avant que les préférences de profils ne pointent vers elles.
- La préférence complète précédente est capturée avant remplacement. Si le commit des préférences échoue, le code restaure les valeurs précédentes avec leurs types SharedPreferences exacts.
- Si le retour arrière échoue lui aussi, les nouvelles images sont conservées pour récupération ; le nettoyage ultérieur échoue volontairement en mode fermé si les profils locaux ne peuvent pas être décodés.
- Le flux cloud supprime le ZIP téléchargé dans le `finally` de la restauration locale, y compris après échec.

## Limites et validations encore nécessaires

- Les tests unitaires ajoutés dans les lots précédents n'ont pas encore été exécutés.
- Aucun test n'a simulé une panne réelle du stockage Android au moment du commit, ni un arrêt brutal du processus entre la publication des images et le commit des préférences.
- Le transfert réel téléphone → tablette reste à effectuer avec les deux appareils, en conservant le téléphone intact jusqu'à vérification du profil, de la progression, de l'Alliance, des routines et des images.
- Les scénarios stockage presque plein, interruption réseau/TUS, redémarrage pendant transfert et restauration sur tablette contenant déjà des données restent à valider sur appareil.

## Conclusion

L'ordre de publication observé est cohérent : valider et préparer, publier les images durables, puis remplacer les préférences ; en cas d'échec, tenter un retour arrière exact et préserver les images si l'état durable devient incertain.

**Statut : audit statique documenté.** Ce lot ne certifie ni l'exécution des tests, ni un transfert réel, ni un APK installable. Aucune build, aucun workflow GitHub Actions et aucun test global n'ont été lancés.
