# Groupe 5953–5992 — audit du pipeline de captures et du cycle de vie des fichiers

Date : 2026-12-17
Dépôt : `macmaxpayne7700-sketch/-Loj-3`
Branche : `android/rebuild-from-main`

## Périmètre inspecté

- `capture/CaptureInboxQuarantine.kt`
- `capture/CaptureInboxValueParser.kt`
- `capture/CaptureTempFileCleanup.kt`
- `service/GameForegroundMonitorService.kt` (publication de l'inbox et écriture JPEG)
- `ui/OrphanedCaptureSourceCleanup.kt`
- `ui/OrphanedAnalysisCaptureCleanup.kt`
- Tests associés : quarantaine, parseur d'inbox, nettoyage temporaire et nettoyages de sources orphelines.

## Résultats

### 1. Écriture et publication d'une capture

Le service encode le bitmap en JPEG, rejette une sortie vide, puis passe par `BackupStorageCoordinator.withExclusive` pour enregistrer le fichier et publier son URI dans la file persistante. L'écriture passe par un fichier `.tmp`, synchronise le descripteur, vérifie la longueur et renomme le fichier avant de publier l'URI.

Le drapeau `inboxCommitted` distingue le fichier encore sans propriétaire durable du fichier déjà référencé par la file. En cas d'échec avant commit, le fichier final est supprimé ; après commit, il est conservé pour la reprise au démarrage. Aucun défaut démontré dans ce chemin.

### 2. Validation et quarantaine de l'inbox

Le parseur :
- n'accepte que des URI `file:` absolues, hiérarchiques, locales, sans query ni fragment ;
- vérifie les limites en octets UTF-8 avant le parsing JSON ;
- conserve les lignes valides d'une file partiellement corrompue tout en signalant la corruption ;
- refuse les types inattendus et les valeurs surdimensionnées.

La quarantaine :
- refuse les clés vides ou identiques ;
- limite le journal à 256 Kio et 512 entrées ;
- refuse les types SharedPreferences non pris en charge sans les convertir en chaîne ;
- effectue l'écriture du journal et le retrait/remplacement de la source dans un même commit SharedPreferences ;
- laisse la source intacte si le journal ne peut pas être prolongé.

Les tests présents couvrent notamment les valeurs multioctets, les entrées trop volumineuses, les types inattendus, la concurrence et la préservation de la source en cas d'échec. Aucun défaut démontré.

### 3. Nettoyage des fichiers

Le nettoyage des fichiers temporaires ne cible que les fichiers réguliers nommés `capture_*.tmp`, plus anciens que le seuil, et dont le parent canonique correspond au dossier attendu. Les JPEG finalisés ne sont pas inclus.

Le nettoyage des JPEG orphelins utilise une liste blanche de noms, collecte les URI référencées dans les files, et s'abstient de supprimer quoi que ce soit si une file est corrompue, si une référence sort du dossier privé ou si une quarantaine est en attente. Le nettoyage des images d'analyse applique également une vérification des références des profils et des files.

Les calculs de seuil protègent contre le sous-dépassement d'horloge ; les erreurs fatales JVM sont propagées au lieu d'être absorbées. Les tests existants couvrent les fichiers récents, les images finalisées, les références et les erreurs de nettoyage.

## Décision

Aucun défaut suffisamment démontré pour justifier un changement de code dans ce périmètre. Aucun patch fonctionnel ajouté pour ce lot ; le rapport consigne l'audit et les limites de vérification.

## Vérifications non exécutées volontairement

Conformément à la consigne de chantier, aucun test, lint, build, compilation, génération d'APK ou workflow GitHub Actions n'a été lancé. Les tests listés ont été lus, pas exécutés. Aucun changement Supabase ou production.

## Suite

Poursuivre avec le groupe 5993–6032 sur un sous-système distinct, puis réserver la campagne globale de tests et la génération APK à la fin de l'ensemble des audits.
