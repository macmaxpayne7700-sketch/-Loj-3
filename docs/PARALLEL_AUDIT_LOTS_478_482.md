# Lots 478 à 482 — sauvegardes, transfert et progression

Branche : `android/rebuild-from-main`
Base : `bb270aafe11b1b1e62145ebae820ad2d6938ed2e`

## Lot 478 — contenu réel de l'archive ZIP téléphone → tablette

**AUDITÉ — PRÉSENT**
- L'export migre d'abord les profils Coach avec `ProgressionProfileMigration.loadForBackup`, puis prend un snapshot des préférences.
- Chaque profil exporté conserve ses analyses ; les images référencées sont lues depuis leur URI, copiées en fichiers temporaires privés, hachées SHA-256 et intégrées sous `images/<hash>.bin`.
- Les URI d'analyse sont remplacées dans l'archive par des URI internes `lojbackup://`, puis remappées à l'import.
- Les routines modernes/anciennes, les préférences de progression locales, les objectifs et cases SvS sont également prises en compte.
- Les limites restent explicites : archive 160 Mio, image 32 Mio, 1 000 images, 100 profils ; l'export échoue si une image référencée est inaccessible au lieu de créer une sauvegarde incomplète.

**LIMITE IMPORTANTE**
- L'archive ne sauvegarde que les images référencées par les analyses des profils. Les captures temporaires, inbox non consommée et images orphelines ne sont pas un historique restaurable garanti.
- Garder le téléphone source et traiter la file d'analyse avant le transfert final.

## Lot 479 — intégrité des images et restauration

**AUDITÉ — PROTECTIONS PRÉSENTES**
- Import ZIP borné et contrôlé avant extraction ; validation du conteneur ZIP complet, des entrées, des chemins, des doublons et des empreintes.
- Images importées en fichiers temporaires privés, avec limites, SHA-256, synchronisation disque et renommage avant de publier les références de profil.
- Les préférences sont remplacées sous le verrou de stockage ; en cas d'échec de commit, le code restaure le snapshot précédent et conserve les images nécessaires si le rollback échoue.

**À VALIDER SUR APPAREILS**
- Export réel du téléphone vers fichier SAF, vérification SHA du fichier réécrit par le fournisseur de documents, import sur tablette, ouverture de chaque capture.
- Simuler manque d'espace, URI révoquée, fermeture forcée et redémarrage entre staging des images et commit des profils. Aucun test appareil exécuté ici.

## Lot 480 — sauvegarde cloud de profil vs archive ZIP

**ÉCART FONCTIONNEL CONFIRMÉ**
- Le payload cloud de profil `CloudGameAccountProfilePayload` contient `SavedPlayerProfile` et, si disponible, `ProgressionPlayerProfile`.
- Il ne contient pas les octets des captures/images, les routines locales ni les préférences locales SvS.
- L'archive ZIP est le mécanisme de transfert complet des éléments locaux et des images référencées ; la sauvegarde cloud de profil est un mécanisme distinct et plus limité.
- Les anciennes lignes cloud sans enveloppe restent lisibles. Quand la progression est absente d'une ancienne ligne, le champ nullable ne doit pas être interprété comme une preuve que la progression locale de destination est correcte.

**RISQUE À TRAITER**
- Sur une tablette ayant déjà une progression locale différente, la restauration d'une ancienne ligne cloud sans progression peut laisser des données locales préexistantes. La politique doit être explicite : conserver avec avertissement, ou remplacer uniquement après confirmation et snapshot de sécurité. Ne pas modifier ce comportement sans décision produit et tests de migration.

## Lot 481 — identité et adoption d'un profil local

**AUDITÉ — PROTECTIONS PRÉSENTES**
- Le registre distingue profil invité, profil non réclamé, profil lié à un compte et état invalide.
- La synchronisation cloud est autorisée seulement si le propriétaire enregistré correspond à l'identifiant du compte connecté.
- L'adoption d'un ancien profil exige une archive ZIP exportée et vérifiée, une confirmation explicite, et une empreinte de snapshot identique à celle approuvée.
- Un profil appartenant à un autre compte ne peut pas être adopté.

**À VALIDER**
- Parcours téléphone→tablette avec même compte, compte différent, profil invité, ancien profil non réclamé, changement de session durant l'opération et restauration après changement de compte.
- Ne pas supprimer le profil source ni ses images après adoption ; aucune validation réelle sur appareils effectuée.

## Lot 482 — catalogue de progression et fiabilité des coûts

**AUDITÉ — PROVENANCE PARTIELLE**
- `ProgressionCatalog` indique explicitement que les valeurs sont des références communautaires et non des valeurs vérifiées dans le client du jeu.
- La source et la date de vérification sont codées dans le catalogue (`lojwiki.com`, `2026-11-25`).
- Les coûts/temps doivent donc rester présentés comme estimations sourcées, sans les confondre avec l'inventaire réel du joueur ni garantir la couverture de tous les bâtiments.

**À FAIRE**
- Inventaire de couverture par bâtiment/niveau, date de vérification par source, champs manquants et provenance des valeurs Forticlad/recherche/troupes.
- Afficher « incomplet » ou « à confirmer » lorsque le catalogue ne couvre pas une étape ; ne jamais calculer un total certain à partir de coûts inconnus.
- Revalidation externe des pages source nécessaire avant de déclarer les valeurs à jour.

## Bilan

- **AUDITÉ :** export ZIP, images référencées, restauration transactionnelle, enveloppe cloud, registre de propriété, provenance du catalogue.
- **CONFIRMÉ :** ZIP et sauvegarde cloud ne couvrent pas les mêmes données ; les captures temporaires/inbox ne sont pas une archive garantie.
- **À FAIRE :** tests de transfert sur deux appareils, choix de politique pour les anciennes lignes cloud sans progression, audit de couverture du catalogue.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON TOUCHÉ :** données locales/cloud, profils, captures, secrets, migrations appliquées et projet Supabase.
- `main` intact ; lots K et N réservés à la validation finale et à la génération APK.
