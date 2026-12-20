# Lots 125–129 — sauvegardes ZIP cloud, reprise TUS et intégrité

Branche : `android/rebuild-from-main`. Audit statique de `SupabaseAuthRepository` et de la carte de sauvegarde cloud. Aucun test, build, workflow Actions ou APK exécuté.

## Lot 125 — préparation et lancement d'un upload ZIP
- **AUDITÉ / GARDE-FOU PRÉSENT** : upload limité à un fichier privé non vide de 1 à 160 Mio ; compte authentifié vérifié ; empreinte SHA-256 calculée ; chemin objet lié à l'identifiant du compte et à un UUID.
- **AUDITÉ / GARDE-FOU PRÉSENT** : un upload précédent en attente bloque la création d'une nouvelle archive.
- **AUDITÉ / GARDE-FOU PRÉSENT** : état de reprise enregistré avant le démarrage du protocole TUS ; les échecs ordinaires conservent l'état et le fichier de reprise.
- **À FAIRE** : tester le refus de fichier hors `noBackupFilesDir`, limites de taille, empreinte et échec d'écriture du checkpoint initial.
- **NON MODIFIÉ** : aucun fichier ZIP ou objet Storage.

## Lot 126 — reprise après interruption de processus
- **AUDITÉ / GARDE-FOU PRÉSENT** : reprise réservée au compte propriétaire de l'upload ; chemin privé, taille et SHA-256 du fichier local revérifiés avant transfert.
- **AUDITÉ / GARDE-FOU PRÉSENT** : le code recherche d'abord si l'objet final a déjà été créé, afin de traiter le crash après finalisation distante et avant effacement du checkpoint local.
- **RISQUE RÉSIDUEL** : si l'objet existe déjà, le checkpoint est effacé avant la suppression du fichier local ; un crash entre les deux laisse un fichier privé orphelin. Cela ne supprime pas l'archive distante ni la source du téléphone, mais peut consommer de l'espace.
- **À FAIRE** : test de crash à chaque frontière (avant finalisation, après finalisation, après effacement checkpoint, avant suppression fichier) et politique de nettoyage sûre des fichiers d'upload terminés orphelins.

## Lot 127 — protection de l'état de reprise
- **AUDITÉ / GARDE-FOU PRÉSENT** : payload de reprise chiffré AES/GCM ; IV et payload enregistrés par commit synchrone ; effacement du checkpoint également synchrone.
- **AUDITÉ / GARDE-FOU PRÉSENT** : la lecture refuse état partiel, identifiant utilisateur invalide, chemin d'objet hors préfixe utilisateur, SHA-256 invalide, taille/offset hors limites et URL TUS non conforme.
- **AUDITÉ / GARDE-FOU PRÉSENT** : URL de reprise restreinte à HTTPS et à l'hôte Storage du projet attendu ; aucun bearer token ne doit être transmis à un hôte arbitraire.
- **À FAIRE** : tests unitaires de corruption AES/GCM, IV absent, payload absent, mauvais compte, mauvais préfixe, offset hors limites, redirection et URL hostile.
- **NON MODIFIÉ** : aucun secret, jeton ou état chiffré.

## Lot 128 — liste et téléchargement des archives cloud
- **AUDITÉ / GARDE-FOU PRÉSENT** : liste Storage filtrée par préfixe du compte actif, pagination bornée, doublons de page refusés, noms ZIP et SHA-256 validés.
- **AUDITÉ / GARDE-FOU PRÉSENT** : téléchargement refuse une archive d'un autre compte, contrôle chemin/UUID/hash/taille et vérifie l'intégrité avant de rendre le fichier à la restauration.
- **À FAIRE** : tests pagination (pages répétées, >100 éléments, limite), metadata manquantes, mauvais préfixe, contenu tronqué et hash incorrect.
- **NON MODIFIÉ** : aucune archive cloud téléchargée ou supprimée.

## Lot 129 — couverture de tests du protocole cloud
- **AUDITÉ** : le dépôt contient des tests pour l'archive locale, les payloads de profils cloud et l'identité de lot.
- **ÉCART DE COUVERTURE** : aucun fichier de test Kotlin dédié à `SupabaseAuthRepository` n'apparaît dans l'arbre de la branche. Les séquences TUS, la persistance du checkpoint, le renouvellement de session et la liste/téléchargement Storage ne disposent donc pas d'une suite dédiée visible.
- **À FAIRE** : extraire des validateurs purs pour l'état TUS/URL/chemins, puis ajouter un transport HTTP injectable ou un serveur de test pour simuler offsets, reprises, réponses expirées, interruptions et changements de compte.
- **NON EXÉCUTÉS** : aucun test ou appel réseau de vérification effectué.

## Bilan des lots 125–129
- **FAIT / AUDITÉ** : upload ZIP privé, reprise TUS chiffrée, contrôle du compte, empreinte et validation d'URL.
- **RISQUE RÉSIDUEL** : fichier temporaire privé orphelin si arrêt après effacement du checkpoint et avant suppression locale.
- **À FAIRE** : tests protocolaires dédiés et nettoyage non destructif des fichiers d'upload terminés.
- Aucun fichier source modifié ; aucune donnée, archive, session, token, compte ou donnée Supabase modifié/supprimé.
