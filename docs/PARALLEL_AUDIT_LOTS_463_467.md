# Lots 463 à 467 — chaîne OCR, identité de profil et reprise des captures

Branche : `android/rebuild-from-main`
Base : `01e882176c69d87b47fa6a2180178f68c6aff538`
Portée : contrôle du parcours capture partagée / MediaProjection → stockage privé → file persistante → analyse OCR → profil actif.

## Lot 463 — copie durable des captures partagées

**AUDITÉ — PROTECTIONS PRÉSENTES**
- La copie utilise un fichier UUID dans le dossier privé `filesDir/analysis-captures`.
- Le flux est borné à 32 Mio, copié par blocs, synchronisé avec `fd.sync()`, puis vérifié avant de retourner l'URI privée.
- Les flux qui renvoient temporairement zéro octet sont traités sans boucle infinie.
- Une erreur pendant la copie supprime le fichier partiel ; les erreurs fatales et l'annulation ne sont pas transformées en erreur ordinaire récupérable.

**À VALIDER**
- Fournisseurs Android réels (SAF, galerie, partage inter-applications), stockage plein et arrêt du processus pendant la copie.

## Lot 464 — commit de la file et conservation de la source

**AUDITÉ — PROTECTIONS PRÉSENTES**
- Les URI ne sont publiées dans la file qu'après copie privée et commit SharedPreferences.
- Si le commit de la file échoue, les copies privées de cette tentative sont supprimées et l'inbox source n'est pas consommée par le chemin d'appel.
- Le traitement de l'inbox supprime chaque URI uniquement après vérification qu'elle est retrouvée dans la file durable.
- Les écritures de file et le nettoyage utilisent le verrou global de stockage (lots 458–462).

**À VALIDER**
- Échec réel de `commit()`, disque plein et interruption entre copie privée, commit de file et retrait de l'inbox. Aucun test de panne déterministe n'a été exécuté dans ce lot.

## Lot 465 — identité du profil pendant le consentement et l'analyse

**AUDITÉ — PROTECTIONS PRÉSENTES**
- Les captures MediaProjection portent l'identifiant du profil d'origine.
- Le payload n'est ajouté à la file que si son `profileId` correspond au profil actif ; sinon l'inbox du profil source reste conservée.
- Le changement de profil est refusé pendant staging, analyse, revue, sauvegarde/restauration ou lorsqu'une capture attend encore.
- Le traitement OCR ne peut donc pas être réaffecté à un autre profil par un simple changement de profil pendant son exécution.

**À VALIDER**
- Test appareil : changer de profil pendant le dialogue Android de consentement, revenir au profil d'origine et confirmer que la capture n'est consommée qu'une fois.

## Lot 466 — routage linguistique OCR

**CORRIGÉ — COUVERTURE DE TEST ÉCRITE**
- Le normaliseur retire la région locale et normalise la casse.
- Les codes ZH, JA et KO sélectionnent les reconnaisseurs ML Kit dédiés ; RU ajoute le passage Tesseract facultatif ; les autres codes utilisent le reconnaisseur latin.
- Deux cas de test supplémentaires couvrent IT/JA/KO et un code non spécialisé (PT), sans prétendre que l'interface propose déjà ces langues.

Commit du test : `d7f1125d6460ed699e63793cfb752792aba168a3`.

**NON EXÉCUTÉ :** les tests restent écrits uniquement. Le sélecteur de langue visible de l'application et la traduction intégrée restent un chantier distinct ; ce lot ne les déclare pas terminés.

## Lot 467 — reprise après interruption et limites restantes

**AUDITÉ — À VALIDER**
- Une file persistée restaure les éléments interrompus avec le statut `analyzing` en `waiting`.
- Les fichiers manquants, vides, trop volumineux, hors du dossier privé ou les préférences mal formées sont mis en quarantaine plutôt que réinjectés.
- Les erreurs d'analyse ordinaires sont conservées comme statut `error` ; l'annulation n'est pas convertie en échec métier.
- Le bitmap décodé pour l'analyse locale est recyclé après la reconnaissance OCR ; le bitmap amélioré est également libéré après son passage.

**À FAIRE**
- Tests déterministes de mort du processus à chaque frontière de persistance et tests instrumentés sur Android.
- Vérification de reprise après mise à jour de l'application et après révocation d'un accès URI externe.
- Corpus robot OCR anonymisé et annoté toujours requis pour valider la précision des champs ; aucun nouveau parseur robot n'est inventé dans ce lot.
- La restauration des langues dans l'interface, la traduction intégrée et les fonctionnalités visuelles manquantes ne sont pas couvertes par ce lot.

## Bilan et statut

- **FAIT :** contrôles de code capture/file/profil/OCR réalisés ; deux tests de normalisation linguistique ajoutés.
- **AUDITÉ NON MODIFIÉ :** copie privée, commit durable, contrôle de profil et reprise de file ; protections présentes dans le code examiné.
- **ÉCRIT NON EXÉCUTÉ :** tests linguistiques ajoutés.
- **À FAIRE :** tests de panne, concurrence et validation appareil ; corpus robot OCR ; sélecteur multilingue et traduction intégrée.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON TOUCHÉ :** données locales/cloud, profils, captures utilisateur, secrets, migrations et projet Supabase.
- `main` reste intact. Lots K et N restent réservés à la validation finale et à la génération de l'APK.
