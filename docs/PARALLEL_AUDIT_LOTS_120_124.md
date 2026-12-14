# Lots 120–124 — identité cloud, adoption et notifications FCM

Branche : `android/rebuild-from-main`. Audit statique complémentaire du commit de départ `f7f58378e9a1355f478b180abcc92affce634c63`. Aucun build, test, workflow Actions ou APK exécuté.

## Lot 120 — adoption locale vers un compte Supabase
- **AUDITÉ / GARDE-FOU PRÉSENT** : l'écran appelle `withSessionLock` avant `BackupStorageCoordinator`; l'identité est relue dans la section protégée, puis l'archive et l'empreinte approuvées sont revérifiées.
- **AUDITÉ / GARDE-FOU PRÉSENT** : l'adoption exige une confirmation explicite, un profil local existant, un registre valide et une sauvegarde ZIP vérifiée ; seul le registre de propriété est écrit.
- **AUDITÉ / GARDE-FOU PRÉSENT** : échec du commit = adoption refusée ; le profil et l'ancien propriétaire restent inchangés.
- **À FAIRE** : test de concurrence session A→déconnexion→session B pendant ouverture du sélecteur et test de commit registre refusé.
- **NON MODIFIÉ** : aucun marqueur de propriété ni compte.

## Lot 121 — envoi cloud multi-profils
- **AUDITÉ / GARDE-FOU PRÉSENT** : la sauvegarde capture l'identité initiale, lit un instantané durable sous `BackupStorageCoordinator`, valide les identifiants/noms, les droits de propriété, les profils et les données du Coach avant le premier envoi.
- **AUDITÉ / GARDE-FOU PRÉSENT** : les captures/images locales sont retirées du payload cloud ; chaque envoi et la relecture finale vérifient l'identité attendue.
- **RISQUE CONNU / PARTIEL** : les écritures REST sont séquentielles et non transactionnelles ; un préfixe de profils peut être envoyé avant une erreur réseau ou un changement de compte. L'interface compte les profils déjà envoyés et propose de reprendre avec les mêmes identifiants, sans doublons.
- **À FAIRE** : tests intégrés changement de compte entre deux envois, échec au profil N, reprise idempotente et profil modifié localement pendant la préparation.
- **NON MODIFIÉ** : aucun profil cloud ni payload.

## Lot 122 — lecture cloud et attribution du propriétaire
- **AUDITÉ / GARDE-FOU PRÉSENT** : la lecture rafraîchit la session, vérifie l'identité attendue lorsqu'elle est fournie, filtre les lignes sur l'utilisateur authentifié et conserve `ownerUserId` dans le modèle retourné.
- **À FAIRE** : rendre l'identité attendue obligatoire sur les API de lot afin d'empêcher les futurs appelants d'oublier le garde-fou ; ajouter test d'un compte changé avant la lecture finale.
- **NON MODIFIÉ** : aucune ligne distante.

## Lot 123 — session Supabase, refresh et déconnexion
- **AUDITÉ / GARDE-FOU PRÉSENT** : connexion/renouvellement utilisent le mutex de session ; le refresh vérifie que les jetons stockés n'ont pas changé pendant la requête avant d'écrire le résultat.
- **AUDITÉ / GARDE-FOU PRÉSENT** : la déconnexion prend le mutex FCM puis le mutex de session, supprime le jeton de l'ancien compte au mieux, tente la révocation distante sans bloquer la déconnexion sur une panne réseau et efface les jetons locaux par commit synchrone.
- **À FAIRE** : tests instrumentés d'entrelacement login/refresh/signOut, panne réseau de révocation et commit local de suppression refusé.
- **NON MODIFIÉ** : aucune session ou donnée d'authentification.

## Lot 124 — enregistrement et contenu des notifications
- **AUDITÉ / GARDE-FOU PRÉSENT** : l'enregistrement FCM prend le mutex dédié, rafraîchit la session avant d'associer le jeton au compte et partage le mutex avec la déconnexion.
- **AUDITÉ / GARDE-FOU PRÉSENT** : le push Android ne montre pas le contenu du message ; il vérifie permission, compte destinataire et identifiant de message, puis ouvre l'inbox protégée.
- **ÉCART DÉJÀ CONNU** : les libellés de secours couvrent FR/EN/DE/TR/RU/ZH ; IT/JA/KO restent non activés dans `AppLanguage`.
- **À FAIRE** : test Firebase `onNewToken` retardé pendant A→signOut→B, double callback et tests d'intégration de l'inbox RLS.
- **NON MODIFIÉ** : aucun jeton FCM, annonce, message ou secret.

## Bilan des lots 120–124
- **FAIT / AUDITÉ** : adoption verrouillée session→stockage, payload cloud validé et épinglé à l'identité, refresh/signOut et association FCM protégés.
- **RISQUE RÉSIDUEL** : envoi cloud multi-profils non transactionnel ; reprise idempotente prévue mais non validée par exécution.
- **À FAIRE** : tests de concurrence, de reprise et d'échec de persistance listés dans chaque lot.
- **NON EXÉCUTÉS** : tous les tests, compilation, lint, build, Actions et APK.
- Aucune donnée utilisateur, profil cloud, session, token, compte ou donnée Supabase modifié/supprimé.
