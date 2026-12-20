# Audit parallèle — lots 190 à 194

Branche examinée : `android/rebuild-from-main`
Périmètre : lecture ciblée du transfert ZIP, de l'écran Alliance, du dépôt Supabase et des notifications FCM.
Aucune migration Supabase appliquée. Aucun test, build, workflow GitHub Actions ou APK lancé.

## Lot 190 — export ZIP : budget mémoire

**AUDITÉ — NON MODIFIÉ**

- L'export lit chaque capture dans un `ByteArray`, conserve les images uniques dans `imageBytes`, sérialise `profiles.json`, puis reconstruit une seconde map `entries` contenant les tableaux complets.
- Le ZIP est ensuite écrit dans un fichier temporaire privé, relu et comparé par SHA-256 avant la copie vers SAF. Cette vérification protège l'intégrité, mais n'élimine pas les copies mémoire.
- Les limites de taille, de nombre d'images, de manifeste et de métadonnées sont présentes.
- **À FAIRE :** exporter les images en flux vers un ZIP temporaire, calculer les sommes de contrôle en flux et conserver la validation de l'archive finale avant de toucher au document SAF. Ne pas supprimer la vérification de relecture.

## Lot 191 — import ZIP : staging et mémoire

**AUDITÉ — NON MODIFIÉ**

- La source physique est d'abord copiée dans un fichier temporaire privé sous une limite stricte de 160 Mio.
- `ZipFile` valide le répertoire central ; `ZipInputStream` valide les en-têtes locaux ; les deux listes doivent correspondre exactement.
- Les chemins, doublons, nombre d'entrées, tailles par entrée, manifeste et SHA-256 sont contrôlés.
- Malgré ce staging robuste, `readArchive` conserve ensuite toutes les entrées en `ByteArray` dans une map avant validation et restauration. La restauration des images écrit ensuite ces tableaux sur disque.
- **À FAIRE :** concevoir un import en deux phases : extraction contrôlée vers un répertoire temporaire, validation intégrale des tailles/empreintes/références, puis publication atomique des images et préférences. Toute erreur avant validation doit laisser les profils de destination inchangés.

## Lot 192 — restauration et récupération après interruption

**AUDITÉ — GARDE-FOUS PRÉSENTS, TESTS APPAREIL À FAIRE**

- Les images sont écrites en fichiers temporaires, synchronisées avec `fd.sync()`, vérifiées par SHA-256 puis renommées avant l'enregistrement des références de profil.
- Les profils et marqueurs sont remplacés dans un commit SharedPreferences ; un rollback est tenté si le commit échoue.
- Si le rollback échoue, les images nouvellement restaurées sont conservées pour éviter de casser des références potentiellement persistées. Le nettoyage au démarrage s'abstient si les profils sont illisibles.
- Les tests unitaires couvrent notamment ZIP tronqué, répertoire central incohérent, chemin traversant, doublons, capture manquante, rollback et conservation des images préexistantes.
- **À FAIRE :** tests instrumentés sur appareil aux frontières de crash : pendant extraction, après renommage d'image, pendant commit, pendant rollback et au redémarrage. Les tests existants n'ont pas été exécutés pendant cet audit.

## Lot 193 — Alliance : changement de compte/alliance et autorisations

**AUDITÉ — NON MODIFIÉ**

- `LaunchedEffect(linkedAllianceId, cloudUserId)` vide les données cloud affichées, le rang serveur, les permissions et les demandes en attente au changement d'alliance ou de compte.
- Les permissions sont dérivées du rang récupéré côté serveur ; le rang local sélectionné dans le profil ne donne pas de droits cloud.
- La récupération des adhésions et demandes personnelles utilise le jeton du compte authentifié et filtre sur son identifiant utilisateur.
- Le parcours d'annulation d'une demande appelle le RPC dédié et recharge les demandes personnelles.
- **RISQUE À TESTER :** requêtes réseau simultanées ou retardées pendant un changement de compte/alliance, retour d'écran et annulation concurrente avec approbation/rejet. Les appels HTTP synchrones sur Dispatchers.IO ne sont pas explicitement annulés par la seule annulation du composable ; vérifier qu'aucun résultat ancien ne réalimente l'interface.
- **À FAIRE :** tests déterministes de réponse retardée et tests serveur de concurrence/RLS. Aucun RPC de départ ou d'exclusion de membre n'est ajouté dans ce lot.

## Lot 194 — FCM : confidentialité et langues

**AUDITÉ — NON MODIFIÉ**

- Le push est volontairement sans contenu d'annonce ; le client exige permission, compte actif, destinataire identique au compte et identifiant de message.
- L'ouverture de la notification transmet un marqueur de navigation et l'identifiant de message ; le contenu doit être relu depuis l'inbox protégée par RLS.
- Le libellé de secours suit la langue du profil actif, mais seules six langues sont gérées ici : FR, EN, DE, TR, RU et ZH. IT, JA et KO retombent actuellement sur le français.
- Les tests existants vérifient les six langues et le repli français, mais pas les courses de changement de compte, permission retirée entre réception et affichage, ni lecture RLS après départ d'alliance.
- **À FAIRE :** étendre les libellés lorsque les traductions validées seront disponibles et ajouter les tests de courses sur appareil. Ne pas ajouter le titre ou le corps de l'annonce au payload FCM.

## État de clôture

- Lots 190–194 : audit consignable ; aucun changement fonctionnel dans ce lot.
- Tests/build/Actions/APK : **NON EXÉCUTÉS**.
- Supabase : **AUCUNE MIGRATION APPLIQUÉE**, aucune donnée distante modifiée.
- Priorités conservées : transfert sans perte, stabilité Android, restauration des fonctions, progression, Alliance, OCR.
- Les lots K et N restent réservés à la phase finale de validation et de production de l'APK.
