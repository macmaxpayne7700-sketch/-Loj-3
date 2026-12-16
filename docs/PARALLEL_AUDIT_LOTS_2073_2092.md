# Lots 2073–2092 — durcissement des générations de l'outbox

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Modifications

Le store `CloudProfilePendingSnapshotStore` a été renforcé afin de préparer une future consommation asynchrone sans réutilisation de génération.

1. **Compteur durable séparé** : un fichier atomique `.generation` conserve le dernier numéro même après suppression du snapshot acquitté.
2. **Allocation après redémarrage** : `writeNext()` lit le compteur persistant et alloue le numéro suivant ; aucun compteur RAM n'est utilisé.
3. **Anti-régression** : `write()` refuse les générations inférieures ou égales à la dernière génération connue.
4. **Acquittement sûr** : `clearIfGeneration()` reste limité à la génération exacte ; l'acquittement d'une ancienne opération ne doit pas supprimer le snapshot plus récent.
5. **Échec fermé** : un snapshot existant illisible/corrompu (fichier principal ou backup AtomicFile) bloque les nouvelles écritures au lieu d'être remplacé silencieusement.
6. **Validation payload** : le JSON doit être un objet valide et respecter la limite UTF-8 de 750 000 octets.

## Tests ajoutés ou étendus

`CloudProfilePendingSnapshotStoreTest.kt` couvre :
- Persistance et allocation de génération après recréation du store.
- Isolation par compte et profil.
- Refus des générations anciennes.
- Conservation du compteur après acquittement et suppression du payload.
- Protection contre l'effacement par un ancien acquittement.
- Refus d'écraser un snapshot corrompu.
- Refus des générations invalides, payloads trop volumineux et JSON malformés.

Tests écrits mais non exécutés.

## Limite importante

Ce groupe sécurise le mécanisme de stockage uniquement. L'outbox n'est toujours pas branchée à l'autosave Compose et le Worker ne la consomme pas. Le profil actif ne bénéficie donc pas encore d'une reprise automatique après fermeture forcée. L'intégration devra également définir un transfert de responsabilité exclusif entre Compose et WorkManager et conserver les contrôles de session/propriété/CAS.

Aucune donnée Supabase ou joueur modifiée. Aucun profil ou backup utilisateur supprimé. Aucun test, compilation, build, lint, workflow Actions ou APK lancé.
