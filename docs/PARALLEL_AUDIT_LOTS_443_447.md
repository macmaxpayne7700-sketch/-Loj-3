# Lots 443 à 447 — reprise TUS, téléchargement cloud et durabilité des captures partagées

Branche : `android/rebuild-from-main`.
Audit statique uniquement. Aucun test, build, lint, workflow GitHub Actions, APK ou appel Supabase n'a été exécuté.

## Lot 443 — reprise TUS après interruption

**Code présent.**
- L'état de reprise est chiffré AES-GCM et écrit avec `commit()` avant le début du transfert.
- L'URL TUS est validée HTTPS et limitée à l'hôte Storage attendu ; les redirections sont désactivées.
- La position est relue côté serveur avant reprise, puis enregistrée après chaque bloc confirmé de 6 Mio.
- Après une réponse réseau ambiguë, le client interroge l'offset serveur ; il n'avance le checkpoint que sur une position confirmée.
- Une URL expirée (404/410 confirmé) crée un nouvel objet immuable ; les erreurs réseau/authentification ne réinitialisent pas l'URL.
- **Tests spécifiques du protocole TUS absents** dans les suites repérées : offsets contradictoires, coupure après PATCH accepté, expiration, erreur de checkpoint et reprise après changement de jeton restent à couvrir.

## Lot 444 — ordre de finalisation et fichier local

**Code présent, fenêtre de récupération identifiée.**
- Nouvel envoi : le checkpoint est effacé après la fin du transfert, mais le fichier ZIP local n'est pas supprimé par `uploadPlayerProfileArchive` lui-même.
- Reprise : si l'objet est déjà finalisé, le code efface le checkpoint puis supprime le fichier ; le même ordre est utilisé après reprise complète.
- Une interruption entre l'effacement du checkpoint et la suppression du fichier peut laisser un ZIP orphelin. Le nettoyage ciblé ajouté précédemment couvre les noms générés `loj-profile-backup-cloud-*.zip`, après vérification qu'aucune reprise TUS n'est en attente.
- Ne pas remplacer cet ordre par une suppression anticipée : le fichier reste nécessaire tant que le serveur n'a pas confirmé la finalisation.

## Lot 445 — téléchargement cloud et restauration

**Code présent.**
- Le téléchargement capture la session active, exige un chemin préfixé par l'UUID du compte, vérifie le nom UUID/hash, borne la taille à 160 Mio et vérifie taille réelle + SHA-256.
- Le flux est écrit sur disque avec `fd.sync()`; en cas d'échec de lecture/validation, la destination est supprimée.
- L'écran crée une destination temporaire dans le cache et ne lance l'import qu'après confirmation explicite ; l'import local conserve ses propres validations/transactions.
- Limite : la session est capturée avant le GET et n'est pas reverrouillée pendant tout le téléchargement. Le jeton utilisé reste celui de cette session ; aucun changement de compte ne change le chemin demandé. Un test instrumenté de changement de compte pendant le GET reste nécessaire.

## Lot 446 — boîte de réception Android et file d'analyse

**Code présent, chaîne de durabilité cohérente au niveau statique.**
- `MainActivity` écrit la boîte de réception partagée par `commit()` avant de publier le lot dans l'état Compose.
- L'application copie ensuite les URI vers la file d'analyse persistée ; elle relit cette file depuis les préférences et ne consomme la boîte de réception que si toutes les sources sont durablement représentées.
- Si l'admission échoue, la boîte reste affichée pour nouvelle tentative.
- La file est séparée par profil ; les fichiers copiés doivent rester dans le répertoire privé des captures et respecter la limite de 32 Mio.
- Restent à tester sur appareil : révocation de permission URI, arrêt forcé entre chaque étape, disque plein, changement de profil pendant admission et redémarrage après copie partielle.

## Lot 447 — synchronisation avec export/import

**Code présent.**
- L'export refuse les captures en attente, en erreur, en cours d'analyse ou de revue, et recontrôle l'état après le sélecteur SAF.
- L'admission des captures et l'export sont sérialisés par mutex ; la restauration vérifie à nouveau l'absence de travail de capture avant remplacement.
- Les accès de sauvegarde sont aussi coordonnés par `BackupStorageCoordinator`.
- Les mutex Compose ne constituent pas une preuve de résistance à un arrêt brutal Android ; les scénarios de crash restent à valider par tests déterministes et sur appareils.

## État consolidé

| Domaine | Statut |
|---|---|
| TUS : checkpoint et offsets confirmés | Code présent |
| TUS : tests réseau/fault injection | À faire |
| ZIP orphelin après finalisation | Nettoyage ciblé présent ; crash test à faire |
| Téléchargement cloud : compte, taille, SHA-256 | Code présent |
| Changement de compte pendant GET | Test instrumenté à faire |
| Share inbox → file persistée | Code présent |
| Crash/permission/disque plein sur appareil | À faire |
| Export/import face aux captures concurrentes | Garde-fous présents ; tests à faire |
| Validation téléphone source → tablette cible | Non effectuée ; P0.7 reste ouvert |

Aucune donnée locale, capture, archive, préférence, compte, secret ou donnée Supabase n'a été modifiée. `main` reste intacte. Aucun test/build/Actions/APK n'a été lancé. Les validations finales restent réservées aux lots K et N.
